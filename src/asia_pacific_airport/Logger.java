/*
Logger.java
- prints every event with a time stamp + the name of the thread printing it
- thread name proves each thread only prints its own actions (e.g. ATC lines come from [ATC])
- System.out is shared by all threads -> log() is static synchronized
 */
package asia_pacific_airport;

public class Logger {

    private static final long START_TIME = System.currentTimeMillis();

    // one lock (Logger.class) for all threads - time + print is atomic, lines never mix
    public static synchronized void log(String message) {
        double elapsed = (System.currentTimeMillis() - START_TIME) / 1000.0;
        String thread = Thread.currentThread().getName();     // whoever called log()
        System.out.printf("[%6.2fs][%s] %s%n", elapsed, thread, message);
    }

    // no lock needed - START_TIME is final
    public static long now() {
        return System.currentTimeMillis() - START_TIME;
    }
}
