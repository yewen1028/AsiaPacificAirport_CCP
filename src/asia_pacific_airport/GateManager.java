/*
 * GateManager.java
 * - Keeps track of the 3 gates: which plane each gate is assigned to,
 *   and whether that plane is docked there.
 * - Monitor object: all methods are synchronized so two planes can never
 *   be given the same gate.
 * - Only the ATC calls into this class (ATC lock -> GateManager lock),
 *   and it never calls back into the ATC, so no deadlock.
 */
package asia_pacific_airport;

public class GateManager {

    public static final int NUM_GATES = 3;

    // plane name assigned to each gate, null = free
    private final String[] assignedTo = new String[NUM_GATES];
    // true while the plane is docked at the gate
    private final boolean[] docked = new boolean[NUM_GATES];

    // gives the first free gate to the plane, returns gate no. (1-3) or -1 if none
    public synchronized int assignGate(String planeName) {
        for (int i = 0; i < NUM_GATES; i++) {
            // check and assign in one step (critical section)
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

    // frees the gate when the plane departs
    public synchronized void releaseGate(int gate) {
        assignedTo[gate - 1] = null;
        docked[gate - 1] = false;
    }

    // number of gates with a plane docked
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
