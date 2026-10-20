/*
 * RefuelTask.java
 * The refuel truck doing its job for one plane. Runs on its own thread so
 * refuelling overlaps with cleaning and the passengers. Uses the shared
 * RefuelTruck semaphore.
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
            // only 1 refuel truck exists, so this blocks until whoever has it is done.
            // It's outside the try on purpose: if we get interrupted while waiting
            // we never got the permit, so we must NOT release one in finally.
            truck.acquire();
            try {
                Logger.log("RefuelTruck: Arrived at Gate-" + gate + ", refuelling " + planeName + ".");
                Thread.sleep(REFUEL_TIME_MS);
                Logger.log("RefuelTruck: Finished refuelling " + planeName + ", leaving Gate-" + gate + ".");
            } finally {
                truck.release();    // no matter what happens, the truck goes back
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
