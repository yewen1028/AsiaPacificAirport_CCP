/*
 * Main.java
 * Driver class. Makes the shared resources once, starts the 6 plane threads,
 * join()s them all and then prints the sanity check + statistics.
 */
package asia_pacific_airport;

import java.util.Random;

public class Main {

    private static final int NUM_PLANES = 6;
    private static final int EMERGENCY_PLANE = 6;

    // Planned arrival times + a small random jitter. Pure random gaps didn't
    // hit the emergency scenario every run, so I staggered them:
    // P1, P2 dock early -> P3 fills the last slot (3/3) -> P4, P5 get denied
    // and circle -> P6 arrives with low fuel while it's still full.
    private static final int[] PLANNED_ARRIVAL_MS = {0, 600, 2400, 2800, 3100, 3500};
    private static final int ARRIVAL_JITTER_MS = 200;

    public static void main(String[] args) throws InterruptedException {
        Random rand = new Random();
        long startMs = System.currentTimeMillis();

        // One of each, and every plane gets the SAME objects. If each plane
        // had its own copy, the locks wouldn't protect anything.
        Runway runway = new Runway();
        GateManager gates = new GateManager();
        RefuelTruck refuelTruck = new RefuelTruck();
        AirTrafficControl atc = new AirTrafficControl(gates, runway);
        Statistics stats = new Statistics();

        System.out.println("=================================================================");
        System.out.println("  Asia Pacific Airport - ATC simulation");
        System.out.println("  1 runway | " + GateManager.NUM_GATES + " gates | max "
                + AirTrafficControl.MAX_PLANES_ON_GROUND + " planes on ground | 1 refuel truck | "
                + NUM_PLANES + " planes");
        System.out.println("=================================================================");

        Plane[] planes = new Plane[NUM_PLANES];
        for (int i = 0; i < NUM_PLANES; i++) {
            int id = i + 1;
            planes[i] = new Plane(id, id == EMERGENCY_PLANE, atc, refuelTruck, stats);

            long arriveAt = PLANNED_ARRIVAL_MS[i] + rand.nextInt(ARRIVAL_JITTER_MS);
            long sleepFor = arriveAt - Logger.now();
            if (sleepFor > 0) {
                Thread.sleep(sleepFor);
            }
            planes[i].start();
        }

        // join every plane before the report - otherwise the stats and the
        // gate check would run while planes are still flying around
        for (Plane p : planes) {
            p.join();
        }

        System.out.println("=================================================================");
        System.out.println("  All planes have finished. End-of-simulation report:");
        System.out.println("=================================================================");
        boolean ok = atc.finalSanityCheck();
        System.out.println("-----------------------------------------------------------------");
        System.out.println("  STATISTICS");
        System.out.println(stats.report());
        System.out.println("-----------------------------------------------------------------");
        System.out.printf("  Total simulation time: %.2fs  |  Sanity check: %s%n",
                (System.currentTimeMillis() - startMs) / 1000.0, ok ? "PASSED" : "FAILED");
        System.out.println("=================================================================");
    }
}
