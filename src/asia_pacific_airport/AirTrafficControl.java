/*
 * AirTrafficControl.java
 * The ATC - gives landing permission, assigns gates, clears the runway and
 * keeps count of planes on the ground (max 3). Monitor object using
 * wait()/notifyAll(). Emergency priority is done by hand with a counter.
 */
package asia_pacific_airport;

import java.util.LinkedHashSet;
import java.util.Set;

public class AirTrafficControl {

    public static final int MAX_PLANES_ON_GROUND = 3;

    private final GateManager gates;
    private final Runway runway;

    // shared by every plane thread - only ever changed inside synchronized methods
    private int onGround = 0;
    private int emergenciesHolding = 0;     // my "priority flag": while > 0, normal planes get refused
    private final Set<String> circling = new LinkedHashSet<>();

    public AirTrafficControl(GateManager gates, Runway runway) {
        this.gates = gates;
        this.runway = runway;
    }

    // ---------- landing ----------

    // Non-blocking on purpose. There's no waiting area on the ground, so if the
    // airport is full the plane just gets denied (-1) and has to go circle.
    public synchronized int requestLanding(String plane) {
        // Check + take the slot inside one synchronized method, so it's atomic.
        // Otherwise two planes could both see 2/3 and both grab the last slot.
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

    // The emergency plane is the only one that actually waits in here, so it
    // gets the next free slot before any circling plane can retry.
    public synchronized int requestEmergencyLanding(String plane) throws InterruptedException {
        Logger.log("ATC: EMERGENCY declared by " + plane + " (fuel shortage). " + status());

        emergenciesHolding++;
        try {
            if (onGround >= MAX_PLANES_ON_GROUND) {
                Logger.log("ATC: " + plane + ", airport is full. You have PRIORITY over "
                        + circling.size() + " circling plane(s) " + circling
                        + " and will get the next free slot. Hold.");
            }
            // while, not if - after waking up I have to re-check the condition
            // (spurious wakeups, or the state changed before we got the lock back)
            while (onGround >= MAX_PLANES_ON_GROUND) {
                wait();     // gives up the ATC lock while waiting, so other planes can still depart
            }
        } finally {
            // in finally so the flag always goes back down - if this thread got
            // interrupted and skipped it, normal planes would be blocked forever
            emergenciesHolding--;
        }
        return grantLanding(plane, true);
    }

    // private + only called from synchronized methods, so we already hold the lock.
    // A gate is always free here: 3 slots = 3 gates, and both get freed together.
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

    // NOT synchronized on purpose. If a plane blocked on the runway lock while
    // holding the ATC lock, nobody else could even ask to land. Waiting outside
    // the monitor stops one busy resource from freezing the whole ATC.
    public void requestRunway(String plane, String purpose) {
        runway.occupy();
        Logger.log("ATC: Runway cleared for " + plane + " to " + purpose + ".");
    }

    // print before unlocking, otherwise the next plane's "cleared" line
    // could show up before this one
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

    public synchronized void planeDeparted(String plane, int gate) {
        gates.releaseGate(gate);
        onGround--;
        Logger.log("ATC: " + plane + " has departed. Gate-" + gate
                + " and one ground slot are free.  " + status());
        // notifyAll instead of notify - wakes every waiting thread and they each
        // re-check their own condition, so the emergency plane can't be missed
        notifyAll();
    }

    // ---------- reporting ----------

    private String status() {
        return "[Ground " + onGround + "/" + MAX_PLANES_ON_GROUND
                + " | Docked " + gates.dockedCount() + "/" + GateManager.NUM_GATES
                + " | Circling " + circling.size() + (circling.isEmpty() ? "" : " " + circling)
                + "]";
    }

    public synchronized boolean finalSanityCheck() {
        boolean ok = gates.allEmpty() && onGround == 0 && circling.isEmpty();
        Logger.log("ATC: Sanity check -> " + gates.describe());
        Logger.log("ATC: Sanity check -> planes on ground = " + onGround
                + ", circling = " + circling.size() + ".  "
                + (ok ? "PASSED: all gates are empty." : "FAILED!"));
        return ok;
    }
}
