/*
 * Logger.java
 * -----------------------------------------------------------------------------
 * Purpose:
 *   A tiny helper that prints one console line with an elapsed-time stamp.
 *
 * Concurrency concept demonstrated:
 *   MUTUAL EXCLUSION ON A SHARED OUTPUT DEVICE (System.out).
 *   Many threads (planes, passengers, refuel truck, cleaning crews) print at
 *   the same moment. log() is a static synchronized method, so only one thread
 *   at a time can build and print its line, and lines never get mixed together.
 *
 * Important:
 *   The Logger is NOT an actor and never speaks for anyone. Each actor passes
 *   in its OWN sentence (e.g. "Plane-3: Landed.") from its OWN thread. The
 *   Logger only adds the time stamp.
 */
package asia_pacific_airport;

public class Logger {

    // Time the simulation started, used to print elapsed seconds.
    private static final long START_TIME = System.currentTimeMillis();

    // static synchronized = the lock is on Logger.class, shared by every thread.
    public static synchronized void log(String message) {
        double elapsed = (System.currentTimeMillis() - START_TIME) / 1000.0;
        System.out.printf("[%6.2fs] %s%n", elapsed, message);
    }

    // Milliseconds since the simulation started (used for statistics).
    public static long now() {
        return System.currentTimeMillis() - START_TIME;
    }
}
