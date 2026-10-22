/*
 * GateManager.java
 * - tracks the 3 gates: which plane has it + docked or not
 * - shared by all planes (through ATC) -> every method synchronized
 */
package asia_pacific_airport;

public class GateManager {

    public static final int NUM_GATES = 3;

    // no deadlock: lock order is always ATC -> GateManager, never the other way

    // shared state
    private final String[] assignedTo = new String[NUM_GATES];   // null = free
    private final boolean[] docked = new boolean[NUM_GATES];

    public synchronized int assignGate(String planeName) {
        for (int i = 0; i < NUM_GATES; i++) {
            // check + take must be atomic, or 2 planes could get the same gate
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

    // synchronized read too - avoids reading half-updated data
    public synchronized int dockedCount() {
        int count = 0;
        for (boolean d : docked) {
            if (d) count++;
        }
        return count;
    }

    // for the sanity check at the end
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
