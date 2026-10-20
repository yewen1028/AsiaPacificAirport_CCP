/*
 * Passenger.java
 * - One passenger, either disembarking or boarding a plane.
 * - Each passenger is its own thread and prints its own action.
 * - The plane starts all passenger threads then join()s them all.
 */
package asia_pacific_airport;

import java.util.Random;

public class Passenger extends Thread {

    private final String planeName;
    private final int gate;
    private final boolean boarding;     // true = boarding, false = disembarking
    private final Random rand = new Random();

    public Passenger(String name, String planeName, int gate, boolean boarding) {
        super(name);                    // thread name = passenger name
        this.planeName = planeName;
        this.gate = gate;
        this.boarding = boarding;
    }

    @Override
    public void run() {
        try {
            // time to walk through the jet bridge
            Thread.sleep(100 + rand.nextInt(400));
            if (boarding) {
                Logger.log(getName() + ": Boarded " + planeName + " at Gate-" + gate + ".");
            } else {
                Logger.log(getName() + ": Disembarked from " + planeName + " at Gate-" + gate + ".");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
