/*
 * Main.java (driver)
 * - Creates the shared resources once (Runway, GateManager, RefuelTruck,
 *   ATC, Statistics) and passes the same objects to every plane.
 * - Starts 6 plane threads, then join()s all of them before printing the
 *   sanity check and statistics.
 * - Arrival times are planned + small random jitter (0-200 ms) so the
 *   congestion scenario shows up every run:
 *     Plane-1, Plane-2 : arrive early, dock at Gate-1 and Gate-2
 *     Plane-3          : takes the last ground slot (3/3, airport full)
 *     Plane-4, Plane-5 : arrive while full -> denied -> circling
 *     Plane-6          : fuel shortage -> EMERGENCY, gets the next free
 *                        slot before Plane-4 and Plane-5
 * - Assumptions: max 50 passengers per plane but 3-6 per batch for readable
 *   output, each gate has its own cleaning crew, only 1 refuel truck.
 */
package asia_pacific_airport;

import java.util.Random;

public class Main {

    private static final int NUM_PLANES = 6;
    private static final int EMERGENCY_PLANE = 6;

    // planned arrival time of each plane in ms (index 0 = Plane-1)
    private static final int[] PLANNED_ARRIVAL_MS = {0, 600, 2400, 2800, 3100, 3500};
    private static final int ARRIVAL_JITTER_MS = 200;

    public static void main(String[] args) throws InterruptedException {
        Random rand = new Random();
        long startMs = System.currentTimeMillis();

        // shared resources, one of each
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

        // start each plane at its arrival time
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

        // wait for all planes to finish
        for (Plane p : planes) {
            p.join();
        }

        // final report (all plane threads are done here)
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
