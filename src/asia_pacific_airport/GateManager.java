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
    // gate numbers are 1-3, array index is 0-2 -> always use (gate - 1)
    private final String[] assignedTo = new String[NUM_GATES];   // null = free
    private final boolean[] docked = new boolean[NUM_GATES];

    public synchronized int assignGate(String planeName) {
        for (int i = 0; i < NUM_GATES; i++) {
            // check + take must be atomic, or 2 planes could get the same gate
            if (assignedTo[i] == null) {
                assignedTo[i] = planeName;
                int gateNumber = i + 1;
                return gateNumber;
            }
        }
        return -1;      // never happens: ATC only lets 3 planes in, and there are 3 gates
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
        String text = "";
        for (int i = 0; i < NUM_GATES; i++) {
            if (i > 0) {
                text += ", ";
            }
            text += "Gate-" + (i + 1) + ": ";
            if (assignedTo[i] == null) {
                text += "empty";
            } else if (docked[i]) {
                text += assignedTo[i] + " (docked)";
            } else {
                text += "reserved for " + assignedTo[i];
            }
        }
        return text;
    }
}
