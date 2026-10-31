/*
Main.java
- creates the shared objects (runway, gates, truck, atc, stats) once
- starts the ATC thread first, then 6 plane threads with random arrival gaps
- join()s all planes, sends SHUTDOWN (poison pill) to ATC, then join()s ATC
- ATC thread prints the sanity check + statistics, not main
 */
package asia_pacific_airport;

import java.util.Random;

public class Main {

    private static final int NUM_PLANES = 6;
    private static final int EMERGENCY_PLANE = 6;

    public static void main(String[] args) throws InterruptedException {
        Random rand = new Random();

        // shared resources - every plane gets the same objects so the locks work
        Runway runway = new Runway();
        GateManager gates = new GateManager();
        RefuelTruck refuelTruck = new RefuelTruck();
        Statistics stats = new Statistics();
        AirTrafficControl atc = new AirTrafficControl(gates, stats);

        System.out.println("=================================================================");
        System.out.println("  Asia Pacific Airport - ATC simulation");
        System.out.println("  1 runway | " + GateManager.NUM_GATES + " gates | max "
                + AirTrafficControl.MAX_PLANES_ON_GROUND + " planes on ground | 1 refuel truck | "
                + NUM_PLANES + " planes");
        System.out.println("=================================================================");

        // ATC gets its own thread - it must be running before the first plane asks
        Thread atcThread = new Thread(atc, "ATC");
        atcThread.start();

        Plane[] planes = new Plane[NUM_PLANES];
        for (int i = 0; i < NUM_PLANES; i++) {
            int id = i + 1;
            planes[i] = new Plane(id, id == EMERGENCY_PLANE, atc, runway, refuelTruck, stats);

            // wait before the next plane arrives
            int gap = rand.nextInt(2000);   // new plane every 0-2 seconds
            Logger.log("-- Plane-" + id + " expected in " + (gap / 1000.0) + "s --");
            Thread.sleep(gap);

            planes[i].start();
        }

        // wait for all planes to leave before the report
        for (Plane p : planes) {
            p.join();
        }

        // poison pill - tells ATC no more planes are coming, ATC does the report and stops
        atc.submit(new Request(Request.Type.SHUTDOWN, "main", -1));
        atcThread.join();   // wait for the ATC report to finish before main ends
    }
}
