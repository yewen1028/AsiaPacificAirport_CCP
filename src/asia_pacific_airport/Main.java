/*
 * Main.java
 * - creates the shared objects (runway, gates, truck, atc, stats) once
 * - starts 6 plane threads with random arrival gaps
 * - join()s all planes, then prints sanity check + statistics
 */
package asia_pacific_airport;

import java.util.Random;

public class Main {

    private static final int NUM_PLANES = 6;
    private static final int EMERGENCY_PLANE = 6;

    // planned arrival + random jitter, so the congested scenario happens every run
    // P1-P3 fill the airport -> P4, P5 denied + circle -> P6 low fuel (emergency)
    private static final int[] PLANNED_ARRIVAL_MS = {0, 600, 2400, 2800, 3100, 3500};
    private static final int ARRIVAL_JITTER_MS = 200;

    public static void main(String[] args) throws InterruptedException {
        Random rand = new Random();
        long startMs = System.currentTimeMillis();

        // shared resources - every plane gets the same objects so the locks work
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
                Logger.log("-- Plane-" + id + " expected in " + String.format("%.1f", sleepFor / 1000.0) + "s --");
                Thread.sleep(sleepFor);
            }
            planes[i].start();
        }

        // wait for all planes to leave before the report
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

        double totalSec = (System.currentTimeMillis() - startMs) / 1000.0;
        String result;
        if (ok) {
            result = "PASSED";
        } else {
            result = "FAILED";
        }
        System.out.printf("  Total simulation time: %.2fs  |  Sanity check: %s%n", totalSec, result);
        System.out.println("=================================================================");
    }
}
