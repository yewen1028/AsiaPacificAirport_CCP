/*
 * Passenger.java
 * One passenger getting on or off a plane. Every passenger is its own Thread,
 * so they all move at the same time and each one prints its own line.
 */
package asia_pacific_airport;

import java.util.Random;

public class Passenger extends Thread {

    private final String planeName;
    private final int gate;
    private final boolean boarding;     // true = boarding, false = disembarking
    private final Random rand = new Random();

    public Passenger(String name, String planeName, int gate, boolean boarding) {
        super(name);    // thread name = passenger name, so only this thread "speaks" as them
        this.planeName = planeName;
        this.gate = gate;
        this.boarding = boarding;
    }

    @Override
    public void run() {
        try {
            // random walk time, so they finish in a random order - proves
            // they're really running concurrently and not one after another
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
