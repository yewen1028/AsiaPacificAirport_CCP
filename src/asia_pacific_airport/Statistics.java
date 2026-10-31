/*
Statistics.java
- collects stats for the end report: max/avg/min wait, planes served, passengers boarded
- shared by ATC thread (waits, planes served) + plane threads (passengers)
  -> every method synchronized (like the lab Counter)
 */
package asia_pacific_airport;

import java.util.ArrayList;

public class Statistics {

    // normal lists, safe because only used in synchronized methods
    // same index = same plane (planeNames.get(0) waited waitTimes.get(0))
    private final ArrayList<String> planeNames = new ArrayList<>();
    private final ArrayList<Long> waitTimes = new ArrayList<>();
    private int planesServed = 0;
    private int passengersBoarded = 0;
    private int passengersDisembarked = 0;

    public synchronized void recordLandingWait(String planeName, long waitMs) {
        planeNames.add(planeName);
        waitTimes.add(waitMs);
    }

    public synchronized void addDisembarked(int n) {
        passengersDisembarked += n;
    }

    // += isn't atomic (read, add, write) - without synchronized updates could get lost
    public synchronized void addBoarded(int n) {
        passengersBoarded += n;
    }

    public synchronized void planeServed() {
        planesServed++;
    }

    // called by ATC thread after all planes join()ed, synchronized anyway to be safe
    public synchronized String report() {
        if (waitTimes.isEmpty()) {
            return "  No planes landed.";
        }

        // start with the first plane, then compare the rest
        long max = waitTimes.get(0);
        long min = waitTimes.get(0);
        String maxPlane = planeNames.get(0);
        String minPlane = planeNames.get(0);
        long total = 0;

        String text = "  Wait-to-land time per plane (first landing request -> landing permission):\n";
        for (int i = 0; i < waitTimes.size(); i++) {
            long w = waitTimes.get(i);
            total += w;
            if (w > max) {
                max = w;
                maxPlane = planeNames.get(i);
            }
            if (w < min) {
                min = w;
                minPlane = planeNames.get(i);
            }
            text += "    " + planeNames.get(i) + " waited " + toSec(w) + "s to land\n";
        }
        long avg = total / waitTimes.size();

        text += "  Maximum wait : " + toSec(max) + "s (" + maxPlane + ")\n";
        text += "  Average wait : " + toSec(avg) + "s\n";
        text += "  Minimum wait : " + toSec(min) + "s (" + minPlane + ")\n";
        text += "  Planes served            : " + planesServed + "\n";
        text += "  Passengers disembarked   : " + passengersDisembarked + "\n";
        text += "  Passengers boarded       : " + passengersBoarded;
        return text;
    }

    // ms -> seconds with 2 decimals, e.g. 2090 -> "2.09"
    private String toSec(long ms) {
        return String.format("%.2f", ms / 1000.0);
    }
}
