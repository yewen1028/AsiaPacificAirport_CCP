/*
 * Passenger.java
 * - one passenger boarding or disembarking, each is its own thread
 * - passengers at all 3 gates move at the same time
 * - assumption: terminal has no capacity limit, passengers always ready
 */
package asia_pacific_airport;

import java.util.Random;

public class Passenger extends Thread {

    private final String planeName;
    private final int gate;
    private final boolean boarding;     // true = boarding, false = disembarking
    private final Random rand = new Random();

    public Passenger(String name, String planeName, int gate, boolean boarding) {
        super(name);    // thread name = passenger name, each prints its own line
        this.planeName = planeName;
        this.gate = gate;
        this.boarding = boarding;
    }

    @Override
    public void run() {
        try {
            // random walk time - random finish order shows they run concurrently
            Thread.sleep(300 + rand.nextInt(700));     // 0.3 to 1 second
            if (boarding) {
                Logger.log(getName() + ": Boarded " + planeName + " at Gate-" + gate + ".");
            } else {
                Logger.log(getName() + ": Disembarked from " + planeName + " at Gate-" + gate + ".");
            }
        } catch (InterruptedException e) {
            Logger.log(getName() + ": Interrupted.");
        }
    }
}
