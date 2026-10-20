/*
 * CleaningTask.java
 * - The cleaning crew at a gate cleaning and restocking a docked plane.
 * - Each gate has its own crew, so no shared lock is needed.
 * - Runs on its own thread at the same time as refuelling and the
 *   passenger exchange. The plane join()s it before undocking.
 */
package asia_pacific_airport;

public class CleaningTask extends Thread {

    private static final int CLEANING_TIME_MS = 2500;

    private final String planeName;

    public CleaningTask(String planeName, int gate) {
        super("CleaningCrew-Gate-" + gate);     // thread name = crew name
        this.planeName = planeName;
    }

    @Override
    public void run() {
        try {
            Logger.log(getName() + ": Cleaning and restocking supplies on " + planeName + ".");
            Thread.sleep(CLEANING_TIME_MS);
            Logger.log(getName() + ": Finished cleaning " + planeName + ".");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
