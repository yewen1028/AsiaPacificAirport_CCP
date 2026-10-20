/*
 * Runway.java
 * - Only 1 runway, used for both landing and takeoff.
 * - Uses a ReentrantLock so only one plane can be on the runway at a time.
 * - Fair lock (true) so planes get the runway in the order they asked.
 * - The same plane thread that calls occupy() must call vacate().
 */
package asia_pacific_airport;

import java.util.concurrent.locks.ReentrantLock;

public class Runway {

    // fair lock = first come first served
    private final ReentrantLock lock = new ReentrantLock(true);

    // blocks until runway is free
    public void occupy() {
        lock.lock();
    }

    // frees the runway for the next plane
    public void vacate() {
        lock.unlock();
    }
}
