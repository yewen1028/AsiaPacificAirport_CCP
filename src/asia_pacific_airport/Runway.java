/*
 * Runway.java
 * The airport's only runway, used for landing AND takeoff.
 * Mutual exclusion with a ReentrantLock, so only one plane is ever on it.
 */
package asia_pacific_airport;

import java.util.concurrent.locks.ReentrantLock;

public class Runway {

    // fair = true so planes get the runway in the order they asked.
    // Without fairness a plane could keep losing the race and get starved.
    private final ReentrantLock lock = new ReentrantLock(true);

    // I used a ReentrantLock instead of synchronized because a plane holds the
    // runway for its whole landing/takeoff and frees it in a different method.
    // A synchronized block can't stay locked across two method calls.
    public void occupy() {
        lock.lock();
    }

    // must be the same thread that locked it (lock ownership).
    // Plane always calls this in a finally so the runway can't get stuck locked.
    public void vacate() {
        lock.unlock();
    }
}
