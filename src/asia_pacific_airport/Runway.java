/*
 * Runway.java
 * - only 1 runway, used for both landing and takeoff
 * - ReentrantLock = only 1 plane on it at a time
 * - plane thread locks it itself, then asks the ATC thread for clearance
 */
package asia_pacific_airport;

import java.util.concurrent.locks.ReentrantLock;

public class Runway {

    // fair lock - planes get the runway in order they asked (no starvation)
    private final ReentrantLock lock = new ReentrantLock(true);

    // ReentrantLock not synchronized - lock and unlock happen in different methods
    public void occupy() {
        lock.lock();
    }

    // same thread that locked it must unlock (Plane calls this in finally)
    public void vacate() {
        lock.unlock();
    }
}
