/*
 * RefuelTask.java
 * - The refuel truck's job for one plane, started by the plane when it
 *   requests the truck. Prints as "RefuelTruck: ...".
 * - Runs on its own thread so refuelling happens at the same time as
 *   cleaning and the passenger exchange.
 * - Uses the shared RefuelTruck semaphore, so only one plane is refuelled
 *   at a time, others wait in acquire().
 * - acquire() before try, release() in finally, so the permit is never leaked.
 */
package asia_pacific_airport;

public class RefuelTask extends Thread {

    private static final int REFUEL_TIME_MS = 1500;

    private final RefuelTruck truck;
    private final String planeName;
    private final int gate;

    public RefuelTask(RefuelTruck truck, String planeName, int gate) {
        super("RefuelTruck-for-" + planeName);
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
            truck.acquire();    // wait for the only truck
            try {
                Logger.log("RefuelTruck: Arrived at Gate-" + gate + ", refuelling " + planeName + ".");
                Thread.sleep(REFUEL_TIME_MS);
                Logger.log("RefuelTruck: Finished refuelling " + planeName + ", leaving Gate-" + gate + ".");
            } finally {
                truck.release();    // always give the truck back
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
