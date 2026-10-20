/*
 * Plane.java
 * - One plane doing its full visit on its own thread:
 *   request landing -> circle if denied -> land -> coast to gate -> dock ->
 *   refuel + clean + disembark + board (concurrently) -> undock ->
 *   request takeoff -> take off -> depart.
 * - Only this thread prints "Plane-N: ..." lines.
 * - At the gate: starts the refuel, cleaning and passenger threads,
 *   then join()s them all before undocking.
 * - When denied, the plane sleeps (circles) outside any lock and retries.
 * - Runway is always released in finally.
 */
package asia_pacific_airport;

import java.util.Random;

public class Plane extends Thread {

    // simulated times (ms)
    private static final int LANDING_TIME_MS = 800;
    private static final int COASTING_TIME_MS = 900;
    private static final int DOCKING_TIME_MS = 300;
    private static final int TAKEOFF_TIME_MS = 800;
    private static final int CIRCLE_MIN_MS = 1000;
    private static final int CIRCLE_JITTER_MS = 500;

    // max 50 passengers, but capped at 3-6 per batch to keep output readable
    public static final int MAX_CAPACITY = 50;
    private static final int MIN_BATCH = 3;
    private static final int MAX_BATCH = 6;

    private final int id;
    private final boolean emergency;
    private final AirTrafficControl atc;
    private final RefuelTruck refuelTruck;
    private final Statistics stats;
    private final Random rand = new Random();

    public Plane(int id, boolean emergency, AirTrafficControl atc,
                 RefuelTruck refuelTruck, Statistics stats) {
        super("Plane-" + id);           // thread name = plane name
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
            long requestedAt = Logger.now();
            int gate;
            if (emergency) {
                Logger.log(me + ": MAYDAY! Fuel shortage. Requesting EMERGENCY Landing.");
                gate = atc.requestEmergencyLanding(me);   // waits with priority if full
            } else {
                Logger.log(me + ": Requesting Landing.");
                gate = atc.requestLanding(me);
                // denied -> circle and try again
                while (gate < 0) {
                    Logger.log(me + ": Landing denied. Circling the airport before retrying.");
                    Thread.sleep(CIRCLE_MIN_MS + rand.nextInt(CIRCLE_JITTER_MS));
                    Logger.log(me + ": Requesting Landing again.");
                    gate = atc.requestLanding(me);
                }
            }
            stats.recordLandingWait(me, Logger.now() - requestedAt);
            Logger.log(me + ": Landing permission received. Will use Gate-" + gate + ".");

            // ---------- 2. land on runway ----------
            atc.requestRunway(me, "land");
            try {
                Logger.log(me + ": Landing on the runway.");
                Thread.sleep(LANDING_TIME_MS);
                Logger.log(me + ": Landed.");
            } finally {
                atc.releaseRunway(me);
            }

            // ---------- 3. coast to gate and dock ----------
            Logger.log(me + ": Coasting to Gate-" + gate + ".");
            Thread.sleep(COASTING_TIME_MS);
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Docked at Gate-" + gate + ".");
            atc.planeDocked(me, gate);

            // ---------- 4. ground services (concurrent) ----------
            // refuel and cleaning run on their own threads during the passenger exchange
            Logger.log(me + ": Requesting the refuelling truck.");
            RefuelTask refuel = new RefuelTask(refuelTruck, me, gate);
            CleaningTask cleaning = new CleaningTask(me, gate);
            refuel.start();
            cleaning.start();

            // 4a. disembark: create all, start all, join all
            int arriving = MIN_BATCH + rand.nextInt(MAX_BATCH - MIN_BATCH + 1);
            Logger.log(me + ": Opening doors. " + arriving + " passengers disembarking.");
            Passenger[] off = new Passenger[arriving];
            for (int i = 0; i < arriving; i++) {
                off[i] = new Passenger("Passenger-" + id + "-" + (i + 1), me, gate, false);
            }
            for (Passenger p : off) p.start();
            for (Passenger p : off) p.join();
            stats.addDisembarked(arriving);
            Logger.log(me + ": All " + arriving + " passengers have disembarked.");

            // 4b. board: create all, start all, join all
            int departing = MIN_BATCH + rand.nextInt(MAX_BATCH - MIN_BATCH + 1);
            Logger.log(me + ": Boarding " + departing + " new passengers.");
            Passenger[] on = new Passenger[departing];
            for (int i = 0; i < departing; i++) {
                on[i] = new Passenger("Passenger-" + id + "-" + (arriving + i + 1), me, gate, true);
            }
            for (Passenger p : on) p.start();
            for (Passenger p : on) p.join();
            stats.addBoarded(departing);
            Logger.log(me + ": All " + departing + " passengers have boarded.");

            // 4c. wait for refuel and cleaning to finish
            Logger.log(me + ": Waiting for refuelling and cleaning to finish.");
            refuel.join();
            cleaning.join();
            Logger.log(me + ": Refuelled, cleaned and ready to go.");

            // ---------- 5. undock ----------
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Undocked from Gate-" + gate + ".");
            atc.planeUndocked(me, gate);

            // ---------- 6. take off ----------
            Logger.log(me + ": Requesting Takeoff.");
            atc.requestRunway(me, "take off");
            try {
                Logger.log(me + ": Taking off.");
                Thread.sleep(TAKEOFF_TIME_MS);
                Logger.log(me + ": Airborne.");
            } finally {
                atc.releaseRunway(me);
            }

            // ---------- 7. depart (frees gate + ground slot) ----------
            Logger.log(me + ": Departed. Goodbye, Asia Pacific Airport!");
            atc.planeDeparted(me, gate);
            stats.planeServed();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Logger.log(me + ": Interrupted, aborting.");
        }
    }
}
