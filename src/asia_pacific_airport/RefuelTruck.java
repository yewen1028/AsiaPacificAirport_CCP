/*
 * RefuelTruck.java
 * - Only 1 refuelling truck shared by all planes.
 * - Uses a Semaphore with 1 permit (1 permit = 1 truck), so only one plane
 *   can be refuelled at a time.
 * - Fair semaphore so planes get the truck in the order they asked.
 * - Created once in Main and shared, so every plane uses the same permit.
 */
package asia_pacific_airport;

import java.util.concurrent.Semaphore;

public class RefuelTruck {

    // 1 permit, fair = first come first served
    private final Semaphore truck = new Semaphore(1, true);

    // true if the truck is being used now (only for printing)
    public boolean isBusy() {
        return truck.availablePermits() == 0;
    }

    // waits until the truck is free
    public void acquire() throws InterruptedException {
        truck.acquire();
    }

    // gives the truck back (called in finally by the caller)
    public void release() {
        truck.release();
    }
}
