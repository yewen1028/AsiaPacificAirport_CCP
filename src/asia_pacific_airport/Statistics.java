/*
 * Statistics.java
 * - Collects the numbers for the end report: wait-to-land time per plane,
 *   planes served, passengers boarded/disembarked.
 * - Works like a shared Counter: many plane threads update it at the same
 *   time, so every method is synchronized to avoid lost updates.
 * - report() is only called by Main after all planes are joined.
 */
package asia_pacific_airport;

import java.util.LinkedHashMap;
import java.util.Map;

public class Statistics {

    // plane name -> ms from first landing request to landing permission
    private final Map<String, Long> landingWaits = new LinkedHashMap<>();
    private int planesServed = 0;
    private int passengersBoarded = 0;
    private int passengersDisembarked = 0;

    public synchronized void recordLandingWait(String planeName, long waitMs) {
        landingWaits.put(planeName, waitMs);
    }

    public synchronized void addDisembarked(int n) {
        passengersDisembarked += n;
    }

    public synchronized void addBoarded(int n) {
        passengersBoarded += n;
    }

    public synchronized void planeServed() {
        planesServed++;
    }

    // builds the stats text (max / avg / min wait + totals)
    public synchronized String report() {
        long max = Long.MIN_VALUE, min = Long.MAX_VALUE, sum = 0;
        String maxPlane = "-", minPlane = "-";
        StringBuilder perPlane = new StringBuilder();

        for (Map.Entry<String, Long> e : landingWaits.entrySet()) {
            long w = e.getValue();
            sum += w;
            if (w > max) { max = w; maxPlane = e.getKey(); }
            if (w < min) { min = w; minPlane = e.getKey(); }
            perPlane.append(String.format("    %-8s waited %6.2fs to land%n", e.getKey(), w / 1000.0));
        }
        int n = landingWaits.size();
        double avg = (n == 0) ? 0 : (double) sum / n;
        if (n == 0) { max = 0; min = 0; }

        StringBuilder sb = new StringBuilder();
        sb.append("  Wait-to-land time per plane (first landing request -> landing permission):\n");
        sb.append(perPlane);
        sb.append(String.format("  Maximum wait : %6.2fs (%s)%n", max / 1000.0, maxPlane));
        sb.append(String.format("  Average wait : %6.2fs%n", avg / 1000.0));
        sb.append(String.format("  Minimum wait : %6.2fs (%s)%n", min / 1000.0, minPlane));
        sb.append(String.format("  Planes served            : %d%n", planesServed));
        sb.append(String.format("  Passengers disembarked   : %d%n", passengersDisembarked));
        sb.append(String.format("  Passengers boarded       : %d", passengersBoarded));
        return sb.toString();
    }
}
