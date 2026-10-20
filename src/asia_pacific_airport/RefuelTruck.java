/*
 * RefuelTruck.java
 * The one refuelling truck for the whole airport.
 * Binary semaphore (1 permit = 1 truck) so only one plane can use it at a time.
 */
package asia_pacific_airport;

import java.util.concurrent.Semaphore;

public class RefuelTruck {

    // Only one RefuelTruck object is made (in Main) and every plane gets it,
    // so they're all fighting over this same permit. Fair = served in order.
    private final Semaphore truck = new Semaphore(1, true);

    // only used to print a "busy" message. The semaphore does the real
    // control - this check could already be out of date a moment later.
    public boolean isBusy() {
        return truck.availablePermits() == 0;
    }

    // blocks until the truck is free
    public void acquire() throws InterruptedException {
        truck.acquire();
    }

    // caller has to do this in a finally. If a permit ever leaked, the truck
    // would be "gone" and every other plane would wait for it forever.
    public void release() {
        truck.release();
    }
}
