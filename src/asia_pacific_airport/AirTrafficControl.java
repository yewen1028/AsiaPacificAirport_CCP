/*
AirTrafficControl.java
- runs on its own thread "ATC" - only this thread makes decisions + prints "ATC:" lines
- planes put Request objects in a queue, ATC takes them one by one and replies
- queue = LinkedList + synchronized + wait()/notifyAll() (no BlockingQueue)
- max 3 planes on the ground (runway + gates), no waiting area -> DENIED planes circle
- emergency requests are taken from the queue first, and get the next free slot
 */
package asia_pacific_airport;

import java.util.ArrayList;
import java.util.LinkedList;

public class AirTrafficControl implements Runnable {

    public static final int MAX_PLANES_ON_GROUND = 3;

    private final GateManager gates;
    private final Statistics stats;

    // request queue - shared by all planes + ATC, only touched inside synchronized (queue)
    private final LinkedList<Request> queue = new LinkedList<>();

    // ATC state - only the ATC thread reads/writes these (thread confinement),
    // planes can't touch them, so no race even without a lock
    private int onGround = 0;
    private final ArrayList<String> circling = new ArrayList<>();
    private final LinkedList<Request> emergencyHold = new LinkedList<>();   // emergency planes holding for a slot
    private String onRunway = null;

    public AirTrafficControl(GateManager gates, Statistics stats) {
        this.gates = gates;
        this.stats = stats;
    }

    // ---------- request queue (called by plane threads / main) ----------

    // just drops the request in the queue - the ATC thread decides, not the caller
    public void submit(Request r) {
        synchronized (queue) {
            queue.add(r);
            queue.notifyAll();      // wake the ATC thread if it is waiting for work
        }
    }

    // ATC thread only - blocks while the queue is empty
    private Request takeNext() throws InterruptedException {
        synchronized (queue) {
            // while not if - re-check after waking up
            while (queue.isEmpty()) {
                queue.wait();       // releases the queue lock so planes can still submit
            }
            // emergency first - jumps ahead of everything already in the queue
            for (Request r : queue) {
                if (r.type == Request.Type.EMERGENCY_LANDING) {
                    queue.remove(r);
                    return r;
                }
            }
            return queue.removeFirst();     // otherwise first come first served
        }
    }

    // ---------- ATC thread main loop ----------

    @Override
    public void run() {
        try {
            while (true) {
                Request r = takeNext();
                // decide outside the queue lock, so planes are never blocked while ATC works
                if (r.type == Request.Type.SHUTDOWN) {
                    finalReport();
                    r.reply(true, -1, 0);
                    return;     // ATC thread ends
                }
                handle(r);
            }
        } catch (InterruptedException e) {
            Logger.log("ATC: Interrupted, shutting down.");
        }
    }

    private void handle(Request r) {
        switch (r.type) {
            case LANDING:
                handleLanding(r);
                break;
            case EMERGENCY_LANDING:
                handleEmergency(r);
                break;
            case RUNWAY_LAND:
                onRunway = r.plane;
                Logger.log("ATC: Runway cleared for " + r.plane + " to land.");
                r.reply(true, r.gate, 0);
                break;
            case TAKEOFF:
                onRunway = r.plane;
                Logger.log("ATC: Runway cleared for " + r.plane + " to take off.");
                r.reply(true, r.gate, 0);
                break;
            case RUNWAY_CLEAR:
                onRunway = null;
                Logger.log("ATC: Runway is now clear (" + r.plane + " has left it).");
                r.reply(true, r.gate, 0);
                break;
            case DOCKED:
                gates.setDocked(r.gate, true);
                Logger.log("ATC: " + r.plane + " confirmed docked at Gate-" + r.gate + ".  " + status());
                r.reply(true, r.gate, 0);
                break;
            case UNDOCKED:
                gates.setDocked(r.gate, false);
                Logger.log("ATC: " + r.plane + " has left Gate-" + r.gate + ".  " + status());
                r.reply(true, r.gate, 0);
                break;
            case DEPARTED:
                handleDeparted(r);
                break;
            default:
                break;
        }
    }

    // ---------- landing ----------

    // airport full = DENIED, plane circles and sends a new request later
    private void handleLanding(Request r) {
        // only the ATC thread changes onGround -> check + take slot can't be split by another plane
        if (onGround < MAX_PLANES_ON_GROUND && emergencyHold.isEmpty()) {
            grantLanding(r, false);
            return;
        }

        if (!circling.contains(r.plane)) {
            circling.add(r.plane);
        }

        String reason;
        if (onGround >= MAX_PLANES_ON_GROUND) {
            reason = "airport full";
        } else {
            reason = "next free slot is reserved for an EMERGENCY landing";
        }
        Logger.log("ATC: Landing Permission DENIED for " + r.plane + " (" + reason
                + "). Circle and retry.  " + status());
        r.reply(false, -1, 0);
    }

    // emergency plane is not denied - ATC keeps its request and answers when a slot frees up
    private void handleEmergency(Request r) {
        Logger.log("ATC: EMERGENCY declared by " + r.plane + " (fuel shortage). " + status());

        if (onGround < MAX_PLANES_ON_GROUND) {
            grantLanding(r, true);
            return;
        }
        Logger.log("ATC: " + r.plane + ", airport is full. You have PRIORITY over "
                + circling.size() + " circling plane(s) " + circling
                + " and will get the next free slot. Hold.");
        emergencyHold.add(r);   // no reply yet -> plane keeps waiting on its request
    }

    // 3 slots = 3 gates, so a gate is always free here
    private void grantLanding(Request r, boolean emergency) {
        onGround++;
        circling.remove(r.plane);
        int gate = gates.assignGate(r.plane);

        long waited = Logger.now() - r.firstAskedAt;
        stats.recordLandingWait(r.plane, waited);

        String extra = "";
        if (emergency && !circling.isEmpty()) {
            extra = " (EMERGENCY PRIORITY, ahead of circling " + circling + ")";
        } else if (emergency) {
            extra = " (EMERGENCY PRIORITY)";
        }
        Logger.log("ATC: Landing Permission granted for " + r.plane + extra
                + ". Gate-" + gate + " assigned.  " + status());
        r.reply(true, gate, waited);    // wakes the plane up
    }

    // ---------- departure ----------

    private void handleDeparted(Request r) {
        gates.releaseGate(r.gate);
        onGround--;
        stats.planeServed();
        Logger.log("ATC: " + r.plane + " has departed. Gate-" + r.gate
                + " and one ground slot are free.  " + status());
        r.reply(true, r.gate, 0);

        // freed slot goes to the holding emergency plane before any circling plane
        if (!emergencyHold.isEmpty()) {
            grantLanding(emergencyHold.removeFirst(), true);
        }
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

    // runs on the ATC thread after main sends SHUTDOWN (all planes already join()ed)
    private void finalReport() {
        System.out.println("=================================================================");
        Logger.log("ATC: All planes have finished. End-of-simulation report:");
        System.out.println("=================================================================");

        // sanity check: all gates empty + nobody left on ground / circling / on runway
        boolean ok = gates.allEmpty() && onGround == 0 && circling.isEmpty()
                && emergencyHold.isEmpty() && onRunway == null;
        Logger.log("ATC: Sanity check -> " + gates.describe());
        String result;
        if (ok) {
            result = "PASSED: all gates are empty.";
        } else {
            result = "FAILED!";
        }
        Logger.log("ATC: Sanity check -> planes on ground = " + onGround
                + ", circling = " + circling.size() + ".  " + result);

        System.out.println("-----------------------------------------------------------------");
        Logger.log("ATC: STATISTICS");
        for (String line : stats.report().split("\n")) {
            Logger.log("ATC:" + line);     // report lines already start with spaces
        }
        System.out.println("-----------------------------------------------------------------");

        String pass;
        if (ok) {
            pass = "PASSED";
        } else {
            pass = "FAILED";
        }
        Logger.log(String.format("ATC: Total simulation time: %.2fs  |  Sanity check: %s",
                Logger.now() / 1000.0, pass));
        System.out.println("=================================================================");
    }
}
