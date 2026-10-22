/*
 * RefuelTruck.java
 * - only 1 refuel truck for the whole airport
 * - binary semaphore (1 permit) = refuels 1 plane at a time
 */
package asia_pacific_airport;

import java.util.concurrent.Semaphore;

public class RefuelTruck {

    // shared by all planes, fair = first come first served
    private final Semaphore truck = new Semaphore(1, true);

    // just for the "busy" message, semaphore does the real control
    public boolean isBusy() {
        return truck.availablePermits() == 0;
    }

    // blocks until the truck is free
    public void acquire() throws InterruptedException {
        truck.acquire();
    }

    // call in finally - a lost permit = truck stuck forever
    public void release() {
        truck.release();
    }
}
