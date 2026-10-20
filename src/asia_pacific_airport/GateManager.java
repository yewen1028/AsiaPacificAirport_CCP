/*
 * GateManager.java
 * Keeps track of the 3 gates - who owns each one and if they're docked yet.
 * It's a monitor: the arrays are shared by all plane threads (through the
 * ATC), so every method is synchronized.
 */
package asia_pacific_airport;

public class GateManager {

    public static final int NUM_GATES = 3;

    // Deadlock avoidance: only the ATC calls into this class, and this class
    // never calls back into the ATC. So locks are always taken in the same
    // order (ATC -> GateManager) and two threads can't end up waiting on each other.

    // shared state, only touched inside synchronized methods
    private final String[] assignedTo = new String[NUM_GATES];   // null = free
    private final boolean[] docked = new boolean[NUM_GATES];

    public synchronized int assignGate(String planeName) {
        for (int i = 0; i < NUM_GATES; i++) {
            // critical section - "is it free?" and "take it" must be atomic.
            // Without the lock two planes could both see the same gate as
            // null and both take it (check-then-act race condition).
            if (assignedTo[i] == null) {
                assignedTo[i] = planeName;
                return i + 1;
            }
        }
        return -1;
    }

    public synchronized void setDocked(int gate, boolean isDocked) {
        docked[gate - 1] = isDocked;
    }

    public synchronized void releaseGate(int gate) {
        assignedTo[gate - 1] = null;
        docked[gate - 1] = false;
    }

    // synchronized even though it only reads - otherwise it could read the
    // array halfway through another thread's update and get a wrong count
    public synchronized int dockedCount() {
        int count = 0;
        for (boolean d : docked) {
            if (d) count++;
        }
        return count;
    }

    public synchronized boolean allEmpty() {
        for (int i = 0; i < NUM_GATES; i++) {
            if (assignedTo[i] != null || docked[i]) return false;
        }
        return true;
    }

    // e.g. "Gate-1: Plane-1 (docked), Gate-2: empty, Gate-3: reserved for Plane-3"
    public synchronized String describe() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < NUM_GATES; i++) {
            if (i > 0) sb.append(", ");
            sb.append("Gate-").append(i + 1).append(": ");
            if (assignedTo[i] == null) {
                sb.append("empty");
            } else if (docked[i]) {
                sb.append(assignedTo[i]).append(" (docked)");
            } else {
                sb.append("reserved for ").append(assignedTo[i]);
            }
        }
        return sb.toString();
    }
}
