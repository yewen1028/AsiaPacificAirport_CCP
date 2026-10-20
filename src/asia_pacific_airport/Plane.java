/*
 * Plane.java
 * One plane = one thread, doing the full cycle: land -> gate -> services ->
 * takeoff. Uses the ATC monitor and the runway lock, and spawns child threads
 * (refuel, cleaning, passengers) which it join()s before leaving the gate.
 */
package asia_pacific_airport;

import java.util.Random;

public class Plane extends Thread {

    private static final int LANDING_TIME_MS = 800;
    private static final int COASTING_TIME_MS = 900;
    private static final int DOCKING_TIME_MS = 300;
    private static final int TAKEOFF_TIME_MS = 800;
    private static final int CIRCLE_MIN_MS = 1000;
    private static final int CIRCLE_JITTER_MS = 500;

    // assumption: max 50 passengers, but I cap each batch at 3-6 so the output stays readable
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
        super("Plane-" + id);   // only this thread ever prints "Plane-N: ..." lines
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
                gate = atc.requestEmergencyLanding(me);   // waits inside the ATC with priority instead of circling
            } else {
                Logger.log(me + ": Requesting Landing.");
                gate = atc.requestLanding(me);
                while (gate < 0) {
                    Logger.log(me + ": Landing denied. Circling the airport before retrying.");
                    // the "circling" sleep happens outside any lock, so a plane
                    // in the air isn't holding up the ATC for everyone else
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
                // finally so the runway is ALWAYS unlocked - if it stayed locked
                // every other plane would be stuck waiting forever
                atc.releaseRunway(me);
            }

            // ---------- 3. coast to gate and dock ----------
            // runway's already released, coasting doesn't need it - next plane can use it now
            Logger.log(me + ": Coasting to Gate-" + gate + ".");
            Thread.sleep(COASTING_TIME_MS);
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Docked at Gate-" + gate + ".");
            atc.planeDocked(me, gate);

            // ---------- 4. ground services (concurrent) ----------
            // start refuel + cleaning first so they overlap with the passenger exchange
            Logger.log(me + ": Requesting the refuelling truck.");
            RefuelTask refuel = new RefuelTask(refuelTruck, me, gate);
            CleaningTask cleaning = new CleaningTask(me, gate);
            refuel.start();
            cleaning.start();

            int arriving = MIN_BATCH + rand.nextInt(MAX_BATCH - MIN_BATCH + 1);
            Logger.log(me + ": Opening doors. " + arriving + " passengers disembarking.");
            Passenger[] off = new Passenger[arriving];
            for (int i = 0; i < arriving; i++) {
                off[i] = new Passenger("Passenger-" + id + "-" + (i + 1), me, gate, false);
            }
            // start them all first, THEN join them all. If I joined inside the
            // start loop the passengers would just go one at a time.
            for (Passenger p : off) p.start();
            for (Passenger p : off) p.join();
            stats.addDisembarked(arriving);
            Logger.log(me + ": All " + arriving + " passengers have disembarked.");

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

            // join() here so the plane can't undock until refuel and cleaning are both done
            Logger.log(me + ": Waiting for refuelling and cleaning to finish.");
            refuel.join();
            cleaning.join();
            Logger.log(me + ": Refuelled, cleaned and ready to go.");

            // ---------- 5. undock ----------
            Thread.sleep(DOCKING_TIME_MS);
            Logger.log(me + ": Undocked from Gate-" + gate + ".");
            atc.planeUndocked(me, gate);

            // ---------- 6. take off ----------
            // same runway lock as landing - one plane on the runway, landing or taking off
            Logger.log(me + ": Requesting Takeoff.");
            atc.requestRunway(me, "take off");
            try {
                Logger.log(me + ": Taking off.");
                Thread.sleep(TAKEOFF_TIME_MS);
                Logger.log(me + ": Airborne.");
            } finally {
                atc.releaseRunway(me);
            }

            // ---------- 7. depart ----------
            // gate + ground slot only get freed after takeoff, since the plane
            // still counts as on the airport grounds until it's in the air
            Logger.log(me + ": Departed. Goodbye, Asia Pacific Airport!");
            atc.planeDeparted(me, gate);
            stats.planeServed();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Logger.log(me + ": Interrupted, aborting.");
        }
    }
}
