/*
 * AirTrafficControl.java
 * - Decides which planes can land, assigns gates, clears planes onto the
 *   runway and counts how many planes are on the ground (max 3).
 * - No waiting area: a normal plane is denied straight away when the airport
 *   is full (returns -1) and has to circle and retry.
 * - Emergency plane gets priority: it waits() inside the ATC until a slot
 *   frees up, and while it is waiting all normal planes are denied.
 *   Priority is done by hand with the emergenciesHolding counter.
 * - Monitor object: shared state is only changed in synchronized methods,
 *   planeDeparted() calls notifyAll() to wake the emergency plane.
 * - requestRunway() is NOT synchronized so a plane waiting for the runway
 *   doesn't block other planes from talking to the ATC.
 * - Only prints the ATC's own decisions ("ATC: ...").
 */
package asia_pacific_airport;

import java.util.LinkedHashSet;
import java.util.Set;

public class AirTrafficControl {

    public static final int MAX_PLANES_ON_GROUND = 3;

    private final GateManager gates;
    private final Runway runway;

    private int onGround = 0;               // planes on runway / taxiway / gates
    private int emergenciesHolding = 0;     // emergency planes waiting for a slot
    private final Set<String> circling = new LinkedHashSet<>(); // denied planes

    public AirTrafficControl(GateManager gates, Runway runway) {
        this.gates = gates;
        this.runway = runway;
    }

    // ---------- landing ----------

    // normal landing request, never blocks. returns gate no. or -1 (circle)
    public synchronized int requestLanding(String plane) {
        // check capacity and take a slot in one step (critical section)
        if (onGround < MAX_PLANES_ON_GROUND && emergenciesHolding == 0) {
            return grantLanding(plane, false);
        }

        circling.add(plane);
        String reason = (onGround >= MAX_PLANES_ON_GROUND)
                ? "airport full"
                : "next free slot is reserved for an EMERGENCY landing";
        Logger.log("ATC: Landing Permission DENIED for " + plane + " (" + reason
                + "). Circle and retry.  " + status());
        return -1;
    }

    // emergency landing (fuel shortage), waits with priority until a slot is free
    public synchronized int requestEmergencyLanding(String plane) throws InterruptedException {
        Logger.log("ATC: EMERGENCY declared by " + plane + " (fuel shortage). " + status());

        emergenciesHolding++;   // normal planes get denied from now on
        try {
            if (onGround >= MAX_PLANES_ON_GROUND) {
                Logger.log("ATC: " + plane + ", airport is full. You have PRIORITY over "
                        + circling.size() + " circling plane(s) " + circling
                        + " and will get the next free slot. Hold.");
            }
            // while loop to re-check after every wake up
            while (onGround >= MAX_PLANES_ON_GROUND) {
                wait();     // releases the ATC lock while waiting
            }
        } finally {
            emergenciesHolding--;   // always undo, even if interrupted
        }
        return grantLanding(plane, true);
    }

    // only called while holding the ATC lock
    private int grantLanding(String plane, boolean emergency) {
        onGround++;
        circling.remove(plane);
        int gate = gates.assignGate(plane);
        String extra = (emergency && !circling.isEmpty())
                ? " (EMERGENCY PRIORITY, ahead of circling " + circling + ")"
                : (emergency ? " (EMERGENCY PRIORITY)" : "");
        Logger.log("ATC: Landing Permission granted for " + plane + extra
                + ". Gate-" + gate + " assigned.  " + status());
        return gate;
    }

    // ---------- runway ----------

    // blocks outside the ATC lock until the runway is free
    public void requestRunway(String plane, String purpose) {
        runway.occupy();
        Logger.log("ATC: Runway cleared for " + plane + " to " + purpose + ".");
    }

    public void releaseRunway(String plane) {
        Logger.log("ATC: Runway is now clear (" + plane + " has left it).");
        runway.vacate();
    }

    // ---------- gates ----------

    public synchronized void planeDocked(String plane, int gate) {
        gates.setDocked(gate, true);
        Logger.log("ATC: " + plane + " confirmed docked at Gate-" + gate + ".  " + status());
    }

    public synchronized void planeUndocked(String plane, int gate) {
        gates.setDocked(gate, false);
        Logger.log("ATC: " + plane + " has left Gate-" + gate + ".  " + status());
    }

    // ---------- departure ----------

    // frees gate + ground slot after takeoff, wakes up the emergency plane
    public synchronized void planeDeparted(String plane, int gate) {
        gates.releaseGate(gate);
        onGround--;
        Logger.log("ATC: " + plane + " has departed. Gate-" + gate
                + " and one ground slot are free.  " + status());
        notifyAll();
    }

    // ---------- reporting ----------

    // only called while holding the ATC lock
    private String status() {
        return "[Ground " + onGround + "/" + MAX_PLANES_ON_GROUND
                + " | Docked " + gates.dockedCount() + "/" + GateManager.NUM_GATES
                + " | Circling " + circling.size() + (circling.isEmpty() ? "" : " " + circling)
                + "]";
    }

    // sanity check at the end of the run
    public synchronized boolean finalSanityCheck() {
        boolean ok = gates.allEmpty() && onGround == 0 && circling.isEmpty();
        Logger.log("ATC: Sanity check -> " + gates.describe());
        Logger.log("ATC: Sanity check -> planes on ground = " + onGround
                + ", circling = " + circling.size() + ".  "
                + (ok ? "PASSED: all gates are empty." : "FAILED!"));
        return ok;
    }
}
