/*
 * Plane.java
 * - each plane is its own thread (only it prints "Plane-N" lines)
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
    private final RefuelTruck refuelTruck;
    private final Statistics stats;
    private final Random rand = new Random();

    public Plane(int id, boolean emergency, AirTrafficControl atc,
                 RefuelTruck refuelTruck, Statistics stats) {
        super("Plane-" + id);   // thread name shows in the log
        this.id = id;
        this.emergency = emergency;
        this.atc = atc;
        this.refuelTruck = refuelTruck;
        this.stats = stats;
    }

    @Override
    public void run() {
        String me = getName();
        try {
            // ---------- 1. request landing ----------
            Logger.log(me + ": Entering Asia Pacific Airport airspace.");
            long requestedAt = Logger.now();
            int gate;
            if (emergency) {
                Logger.log(me + ": MAYDAY! Fuel shortage. Requesting EMERGENCY Landing.");
                gate = atc.requestEmergencyLanding(me);   // gets priority, waits instead of circling
            } else {
                Logger.log(me + ": Requesting Landing.");
                gate = atc.requestLanding(me);
                while (gate == AirTrafficControl.DENIED) {
                    Logger.log(me + ": Landing denied. Circling the airport before retrying.");
                    // airport full - circle (sleep outside the lock), then retry
                    Thread.sleep(CIRCLE_MIN_MS + rand.nextInt(CIRCLE_JITTER_MS));
                    Logger.log(me + ": Requesting Landing again.");
                    gate = atc.requestLanding(me);
                }
            }
            long waited = Logger.now() - requestedAt;
            stats.recordLandingWait(me, waited);
            Logger.log(me + ": Landing permission received after " + String.format("%.2f", waited / 1000.0)
                    + "s. Will use Gate-" + gate + ".");

            // ---------- 2. land on runway ----------
            atc.requestRunway(me, "land");
            try {
                Logger.log(me + ": Landing on the runway.");
                Thread.sleep(LANDING_TIME_MS);
                Logger.log(me + ": Landed.");
            } finally {
                // always release runway, even on interrupt
                atc.releaseRunway(me);
            }

            // ---------- 3. coast to gate and dock ----------
            // runway already freed, next plane can use it while we coast
            Logger.log(me + ": Coasting to Gate-" + gate + ".");
            Thread.sleep(COASTING_TIME_MS);
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Docked at Gate-" + gate + ".");
            atc.planeDocked(me, gate);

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
                off[i] = new Passenger("Passenger-" + id + "-" + (i + 1), me, gate, false);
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
                on[i] = new Passenger("Passenger-" + id + "-" + (arriving + i + 1), me, gate, true);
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
            atc.planeUndocked(me, gate);

            // ---------- 6. coast to runway ----------
            Logger.log(me + ": Coasting from Gate-" + gate + " to the runway.");
            Thread.sleep(COASTING_TIME_MS);

            // ---------- 7. take off ----------
            // same runway lock as landing - 1 plane on runway at a time
            Logger.log(me + ": Requesting Takeoff.");
            atc.requestRunway(me, "take off");
            try {
                Logger.log(me + ": Taking off.");
                Thread.sleep(TAKEOFF_TIME_MS);
                Logger.log(me + ": Airborne.");
            } finally {
                atc.releaseRunway(me);
            }

            // ---------- 8. depart ----------
            // free gate + ground slot only after takeoff (still on grounds till airborne)
            Logger.log(me + ": Departed. Goodbye, Asia Pacific Airport!");
            atc.planeDeparted(me, gate);
            stats.planeServed();

        } catch (InterruptedException e) {
            Logger.log(me + ": Interrupted, aborting.");
        }
    }
}
