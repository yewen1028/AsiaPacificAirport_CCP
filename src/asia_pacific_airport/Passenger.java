/*
Passenger.java
- one passenger boarding or disembarking, each is its own thread
- passengers at all 3 gates move at the same time
- assumption: terminal has no capacity limit, passengers always ready
 */
package asia_pacific_airport;

import java.util.Random;

public class Passenger extends Thread {

    private final String passengerName;     // short name for the message, e.g. Passenger-12
    private final String planeName;
    private final int gate;
    private final boolean boarding;     // true = boarding, false = disembarking
    private final Random rand = new Random();

    public Passenger(int number, String planeName, int gate, boolean boarding) {
        super(planeName + "-Passenger-" + number);    // thread name e.g. Plane-1-Passenger-12
        this.passengerName = "Passenger-" + number;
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
                Logger.log(passengerName + ": Boarded " + planeName + " at Gate-" + gate + ".");
            } else {
                Logger.log(passengerName + ": Disembarked from " + planeName + " at Gate-" + gate + ".");
            }
        } catch (InterruptedException e) {
            Logger.log(passengerName + ": Interrupted.");
        }
    }
}
