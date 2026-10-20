/*
 * Logger.java
 * Prints every line with a time stamp. System.out is shared by every thread
 * in the program, so log() is static synchronized to get mutual exclusion on it.
 */
package asia_pacific_airport;

public class Logger {

    private static final long START_TIME = System.currentTimeMillis();

    // static synchronized = one lock on Logger.class shared by ALL threads.
    // Getting the time and printing it happen as one atomic step, so the
    // lines always come out in time order and never cut into each other.
    public static synchronized void log(String message) {
        double elapsed = (System.currentTimeMillis() - START_TIME) / 1000.0;
        System.out.printf("[%6.2fs] %s%n", elapsed, message);
    }

    // no lock needed, START_TIME is final so any thread can read it safely
    public static long now() {
        return System.currentTimeMillis() - START_TIME;
    }
}
