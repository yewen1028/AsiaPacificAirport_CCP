/*
 * CleaningTask.java
 * Cleaning crew at a gate. Runs on its own thread alongside refuelling and
 * the passengers. No lock needed - I assumed each gate has its own crew,
 * so there's nothing shared between planes here.
 */
package asia_pacific_airport;

public class CleaningTask extends Thread {

    private static final int CLEANING_TIME_MS = 2500;

    private final String planeName;

    public CleaningTask(String planeName, int gate) {
        super("CleaningCrew-Gate-" + gate);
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
