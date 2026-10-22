/*
 * AirTrafficControl.java
 * - gives landing permission, assigns gates, clears the runway
 * - max 3 planes on the ground (runway + gates), no waiting area
 * - monitor: synchronized + wait()/notifyAll()
 * - emergency priority done by hand with a counter
 */
package asia_pacific_airport;

import java.util.ArrayList;

public class AirTrafficControl {

    public static final int MAX_PLANES_ON_GROUND = 3;
    public static final int DENIED = -1;     // returned instead of a gate number

    private final GateManager gates;
    private final Runway runway;

    // shared state - only changed inside synchronized methods
    private int onGround = 0;
    private int emergencyWaiting = 0;     // > 0 = normal planes get refused
    private final ArrayList<String> circling = new ArrayList<>();

    public AirTrafficControl(GateManager gates, Runway runway) {
        this.gates = gates;
        this.runway = runway;
    }

    // ---------- landing ----------

    // doesn't block - airport full = DENIED, plane goes to circle
    public synchronized int requestLanding(String plane) {
        // check + take slot in one synchronized method = atomic (no 2 planes grabbing the last slot)
        if (onGround < MAX_PLANES_ON_GROUND && emergencyWaiting == 0) {
            return grantLanding(plane, false);
        }

        if (!circling.contains(plane)) {
            circling.add(plane);
        }

        String reason;
        if (onGround >= MAX_PLANES_ON_GROUND) {
            reason = "airport full";
        } else {
            reason = "next free slot is reserved for an EMERGENCY landing";
        }
        Logger.log("ATC: Landing Permission DENIED for " + plane + " (" + reason
                + "). Circle and retry.  " + status());
        return DENIED;
    }

    // emergency plane waits here instead of circling -> gets the next free slot first
    public synchronized int requestEmergencyLanding(String plane) throws InterruptedException {
        Logger.log("ATC: EMERGENCY declared by " + plane + " (fuel shortage). " + status());

        emergencyWaiting++;
        try {
            if (onGround >= MAX_PLANES_ON_GROUND) {
                Logger.log("ATC: " + plane + ", airport is full. You have PRIORITY over "
                        + circling.size() + " circling plane(s) " + circling
                        + " and will get the next free slot. Hold.");
            }
            // while not if - re-check after waking up
            while (onGround >= MAX_PLANES_ON_GROUND) {
                wait();     // releases ATC lock so other planes can still depart
            }
        } finally {
            // always reset, or normal planes get blocked forever
            emergencyWaiting--;
        }
        return grantLanding(plane, true);
    }

    // only called from synchronized methods (lock already held)
    // 3 slots = 3 gates, so a gate is always free here
    private int grantLanding(String plane, boolean emergency) {
        onGround++;
        circling.remove(plane);
        int gate = gates.assignGate(plane);

        String extra = "";
        if (emergency && !circling.isEmpty()) {
            extra = " (EMERGENCY PRIORITY, ahead of circling " + circling + ")";
        } else if (emergency) {
            extra = " (EMERGENCY PRIORITY)";
        }
        Logger.log("ATC: Landing Permission granted for " + plane + extra
                + ". Gate-" + gate + " assigned.  " + status());
        return gate;
    }

    // ---------- runway ----------

    // not synchronized - waiting for runway while holding ATC lock would freeze the ATC
    public void requestRunway(String plane, String purpose) {
        runway.occupy();
        Logger.log("ATC: Runway cleared for " + plane + " to " + purpose + ".");
    }

    // log before unlock so the output stays in order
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
        // notifyAll so the waiting emergency plane always wakes up
        notifyAll();
    }

    // ---------- reporting ----------

    // e.g. [Ground 3/3 | Docked 2/3 | Circling 1 [Plane-4]]
    private String status() {
        String s = "[Ground " + onGround + "/" + MAX_PLANES_ON_GROUND
                + " | Docked " + gates.dockedCount() + "/" + GateManager.NUM_GATES
                + " | Circling " + circling.size();
        if (!circling.isEmpty()) {
            s = s + " " + circling;
        }
        return s + "]";
    }

    // end of sim: check all gates empty + nobody left on ground / circling
    public synchronized boolean finalSanityCheck() {
        boolean ok = gates.allEmpty() && onGround == 0 && circling.isEmpty();
        Logger.log("ATC: Sanity check -> " + gates.describe());

        String result;
        if (ok) {
            result = "PASSED: all gates are empty.";
        } else {
            result = "FAILED!";
        }
        Logger.log("ATC: Sanity check -> planes on ground = " + onGround
                + ", circling = " + circling.size() + ".  " + result);
        return ok;
    }
}
