/*
Request.java
- one message from a plane (or main) to the ATC thread
- plane puts it in the ATC queue, then wait()s on it
- ATC thread fills in the answer + notifyAll() -> plane wakes up
- each request is its own small monitor, so a plane only waits for its own answer
 */
package asia_pacific_airport;

public class Request {

    public enum Type {
        LANDING,            // normal landing request
        EMERGENCY_LANDING,  // fuel shortage - handled before everything else
        RUNWAY_LAND,        // plane is on the runway lock, wants clearance to land
        TAKEOFF,            // plane is on the runway lock, wants clearance to take off
        RUNWAY_CLEAR,       // plane has left the runway
        DOCKED,
        UNDOCKED,
        DEPARTED,           // plane is airborne, frees gate + ground slot
        SHUTDOWN            // poison pill from main - ATC does the final report and stops
    }

    // set once in the constructor, never changed -> safe to read without a lock
    public final Type type;
    public final String plane;
    public final int gate;
    public final long firstAskedAt;     // when the plane FIRST asked to land (for wait stats)

    // answer - written by ATC thread, read by plane thread -> synchronized
    private boolean answered = false;
    private boolean granted = false;
    private int assignedGate = -1;
    private long waitedMs = 0;

    public Request(Type type, String plane, int gate) {
        this(type, plane, gate, 0);
    }

    public Request(Type type, String plane, int gate, long firstAskedAt) {
        this.type = type;
        this.plane = plane;
        this.gate = gate;
        this.firstAskedAt = firstAskedAt;
    }

    // called by ATC thread only
    public synchronized void reply(boolean granted, int assignedGate, long waitedMs) {
        this.granted = granted;
        this.assignedGate = assignedGate;
        this.waitedMs = waitedMs;
        this.answered = true;
        notifyAll();    // wake the plane waiting on this request
    }

    // called by the plane - blocks until ATC answers
    public synchronized void waitForReply() throws InterruptedException {
        // while not if - guards against spurious wake-ups
        while (!answered) {
            wait();     // releases this request's lock while waiting
        }
    }

    public synchronized boolean isGranted() {
        return granted;
    }

    public synchronized int getGate() {
        return assignedGate;
    }

    public synchronized long getWaitedMs() {
        return waitedMs;
    }
}
