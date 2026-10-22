/*
 * CleaningTask.java
 * - cleaning + refilling supplies, on its own thread
 * - runs at the same time as refuelling + passengers
 * - assumption: each gate has its own crew -> nothing shared, no lock needed
 */
package asia_pacific_airport;

public class CleaningTask extends Thread {

    private static final int CLEANING_TIME_MS = 4000;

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
            Logger.log(getName() + ": Interrupted.");
        }
    }
}
