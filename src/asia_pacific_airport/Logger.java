/*
 * Logger.java
 * - Prints every console line with a time stamp.
 * - log() is static synchronized so only one thread prints at a time
 *   (lines from different threads won't mix).
 * - Each actor passes in its own message, Logger only adds the time.
 */
package asia_pacific_airport;

public class Logger {

    // start time of the simulation
    private static final long START_TIME = System.currentTimeMillis();

    // lock is on Logger.class, shared by all threads
    public static synchronized void log(String message) {
        double elapsed = (System.currentTimeMillis() - START_TIME) / 1000.0;
        System.out.printf("[%6.2fs] %s%n", elapsed, message);
    }

    // ms since start, used for wait time stats
    public static long now() {
        return System.currentTimeMillis() - START_TIME;
    }
}
