/*
 * Plane.java
 * - each plane is its own thread (only it prints "Plane-N" lines)
 * - plane never decides itself: sends a Request to the ATC thread and waits for the reply
 * - full cycle: land -> coast -> dock -> services -> undock -> coast -> takeoff
 * - refuel, cleaning and passengers run as separate threads at the same time
 * - join()s all of them before undocking
 */
package asia_pacific_airport;

import java.util.Random;

public class Plane extends Thread {

    private static final int LANDING_TIME_MS = 1500;
    private static final int COASTING_TIME_MS = 1500;
    private static final int DOCKING_TIME_MS = 500;
    private static final int TAKEOFF_TIME_MS = 1500;
    private static final int CIRCLE_MIN_MS = 2000;
    private static final int CIRCLE_JITTER_MS = 500;

    // max 50 passengers, but only 3-6 per batch so the output is readable
    public static final int MAX_CAPACITY = 50;

    private final int id;
    private final boolean emergency;
    private final AirTrafficControl atc;
    private final Runway runway;
    private final RefuelTruck refuelTruck;
    private final Statistics stats;
    private final Random rand = new Random();

    public Plane(int id, boolean emergency, AirTrafficControl atc, Runway runway,
                 RefuelTruck refuelTruck, Statistics stats) {
        super("Plane-" + id);   // thread name shows in the log
        this.id = id;
        this.emergency = emergency;
        this.atc = atc;
        this.runway = runway;
        this.refuelTruck = refuelTruck;
        this.stats = stats;
    }

    @Override
    public void run() {
        String me = getName();
        try {
            // ---------- 1. request landing ----------
            Logger.log(me + ": Entering Asia Pacific Airport airspace.");
            long firstAskedAt = Logger.now();
            Request reply;
            if (emergency) {
                Logger.log(me + ": MAYDAY! Fuel shortage. Requesting EMERGENCY Landing.");
                // ATC holds this request until a slot is free -> plane holds in the air meanwhile
                reply = ask(new Request(Request.Type.EMERGENCY_LANDING, me, -1, firstAskedAt));
            } else {
                Logger.log(me + ": Requesting Landing.");
                reply = ask(new Request(Request.Type.LANDING, me, -1, firstAskedAt));
                while (!reply.isGranted()) {
                    Logger.log(me + ": Landing denied. Circling the airport before retrying.");
                    // airport full - circle while holding NO lock, then send a new request
                    Thread.sleep(CIRCLE_MIN_MS + rand.nextInt(CIRCLE_JITTER_MS));
                    Logger.log(me + ": Requesting Landing again.");
                    reply = ask(new Request(Request.Type.LANDING, me, -1, firstAskedAt));
                }
            }
            int gate = reply.getGate();
            Logger.log(me + ": Landing permission received after "
                    + String.format("%.2f", reply.getWaitedMs() / 1000.0)
                    + "s. Will use Gate-" + gate + ".");

            // ---------- 2. land on runway ----------
            // plane locks the runway itself - ReentrantLock must be unlocked by the same thread
            runway.occupy();
            try {
                ask(new Request(Request.Type.RUNWAY_LAND, me, gate));   // ATC clears us to land
                Logger.log(me + ": Landing on the runway.");
                Thread.sleep(LANDING_TIME_MS);
                Logger.log(me + ": Landed.");
                ask(new Request(Request.Type.RUNWAY_CLEAR, me, gate));  // tell ATC before unlocking -> output stays in order
            } finally {
                // always release runway, even on interrupt
                runway.vacate();
            }

            // ---------- 3. coast to gate and dock ----------
            // runway already freed, next plane can use it while we coast
            Logger.log(me + ": Coasting to Gate-" + gate + ".");
            Thread.sleep(COASTING_TIME_MS);
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Docked at Gate-" + gate + ".");
            ask(new Request(Request.Type.DOCKED, me, gate));

            // ---------- 4. ground services (concurrent) ----------
            // refuel + cleaning start first so they overlap with passengers
            Logger.log(me + ": Requesting the refuelling truck.");
            RefuelTask refuel = new RefuelTask(refuelTruck, me, gate);
            CleaningTask cleaning = new CleaningTask(me, gate);
            refuel.start();
            cleaning.start();

            int arriving = 3 + rand.nextInt(4);     // 3 to 6 passengers
            Logger.log(me + ": Opening doors. " + arriving + " passengers disembarking (capacity " + MAX_CAPACITY + ").");
            Passenger[] off = new Passenger[arriving];
            for (int i = 0; i < arriving; i++) {
                off[i] = new Passenger(i + 1, me, gate, false);
            }
            // start all, then join all - so passengers move at the same time
            for (int i = 0; i < arriving; i++) {
                off[i].start();
            }
            for (int i = 0; i < arriving; i++) {
                off[i].join();
            }
            stats.addDisembarked(arriving);
            Logger.log(me + ": All " + arriving + " passengers have disembarked.");

            int departing = 3 + rand.nextInt(4);    // 3 to 6 passengers
            Logger.log(me + ": Boarding " + departing + " new passengers.");
            Passenger[] on = new Passenger[departing];
            for (int i = 0; i < departing; i++) {
                on[i] = new Passenger(arriving + i + 1, me, gate, true);
            }
            for (int i = 0; i < departing; i++) {
                on[i].start();
            }
            for (int i = 0; i < departing; i++) {
                on[i].join();
            }
            stats.addBoarded(departing);
            Logger.log(me + ": All " + departing + " passengers have boarded.");

            // can't undock until refuel + cleaning are done
            Logger.log(me + ": Waiting for refuelling and cleaning to finish.");
            refuel.join();
            cleaning.join();
            Logger.log(me + ": Refuelled, cleaned and ready to go.");

            // ---------- 5. undock ----------
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Undocked from Gate-" + gate + ".");
            ask(new Request(Request.Type.UNDOCKED, me, gate));

            // ---------- 6. coast to runway ----------
            Logger.log(me + ": Coasting from Gate-" + gate + " to the runway.");
            Thread.sleep(COASTING_TIME_MS);

            // ---------- 7. take off ----------
            // same runway lock as landing - 1 plane on runway at a time
            Logger.log(me + ": Requesting Takeoff.");
            runway.occupy();    // fair lock - waits here if another plane is on the runway
            try {
                ask(new Request(Request.Type.TAKEOFF, me, gate));
                Logger.log(me + ": Taking off.");
                Thread.sleep(TAKEOFF_TIME_MS);
                Logger.log(me + ": Airborne.");
                ask(new Request(Request.Type.RUNWAY_CLEAR, me, gate));
            } finally {
                runway.vacate();
            }

            // ---------- 8. depart ----------
            // free gate + ground slot only after takeoff (still on grounds till airborne)
            Logger.log(me + ": Departed. Goodbye, Asia Pacific Airport!");
            ask(new Request(Request.Type.DEPARTED, me, gate));     // ATC frees gate + slot, counts us as served

        } catch (InterruptedException e) {
            Logger.log(me + ": Interrupted, aborting.");
        }
    }

    // send to the ATC queue, then wait() on the request until the ATC thread answers
    private Request ask(Request r) throws InterruptedException {
        atc.submit(r);
        r.waitForReply();
        return r;
    }
}
