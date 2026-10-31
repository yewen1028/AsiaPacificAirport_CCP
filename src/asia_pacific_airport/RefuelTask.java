/*
 * RefuelTask.java
 * - refuels one plane, on its own thread
 * - runs at the same time as cleaning + passengers
 * - started when the plane requests the truck, uses the shared semaphore
 */
package asia_pacific_airport;

public class RefuelTask extends Thread {

    private static final int REFUEL_TIME_MS = 3000;

    private final RefuelTruck truck;
    private final String planeName;
    private final int gate;

    public RefuelTask(RefuelTruck truck, String planeName, int gate) {
        super(planeName + "-Refuel");      // thread name e.g. Plane-1-Refuel
        this.truck = truck;
        this.planeName = planeName;
        this.gate = gate;
    }

    @Override
    public void run() {
        try {
            if (truck.isBusy()) {
                Logger.log("RefuelTruck: Busy with another plane. " + planeName
                        + " is queued for refuelling.");
            }
            // waits if another plane has the truck
            // outside the try - if interrupted here we never got the permit, so don't release
            truck.acquire();
            try {
                Logger.log("RefuelTruck: Arrived at Gate-" + gate + ", refuelling " + planeName + ".");
                Thread.sleep(REFUEL_TIME_MS);
                Logger.log("RefuelTruck: Finished refuelling " + planeName + ", leaving Gate-" + gate + ".");
            } finally {
                truck.release();    // truck always goes back
            }
        } catch (InterruptedException e) {
            Logger.log("RefuelTruck: Interrupted while serving " + planeName + ".");
        }
    }
}
