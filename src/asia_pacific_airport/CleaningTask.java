/*
CleaningTask.java
- cleaning + refilling supplies, on its own thread
- runs at the same time as refuelling + passengers
- assumption: each gate has its own crew -> nothing shared, no lock needed
 */
package asia_pacific_airport;

public class CleaningTask extends Thread {

    private static final int CLEANING_TIME_MS = 4000;

    private final String planeName;
    private final String crew;      // name in the message, e.g. CleaningCrew-Gate-2

    public CleaningTask(String planeName, int gate) {
        super(planeName + "-Cleaning");     // thread name e.g. Plane-1-Cleaning
        this.planeName = planeName;
        this.crew = "CleaningCrew-Gate-" + gate;
    }

    @Override
    public void run() {
        try {
            Logger.log(crew + ": Cleaning and restocking supplies on " + planeName + ".");
            Thread.sleep(CLEANING_TIME_MS);
            Logger.log(crew + ": Finished cleaning " + planeName + ".");
        } catch (InterruptedException e) {
            Logger.log(crew + ": Interrupted.");
        }
    }
}
