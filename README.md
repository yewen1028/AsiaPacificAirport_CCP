# Asia Pacific Airport Simulation

A multithreaded airport in plain Java. Six planes share one runway, three gates and one refuel truck, and an Air Traffic Control (ATC) thread decides who goes next.

Individual assignment for Concurrent Programming at Asia Pacific University.

## Run it

You need a JDK. There are no other dependencies.

```bash
javac -d out src/asia_pacific_airport/*.java
java -cp out asia_pacific_airport.Main
```

A run takes about 30 seconds. Arrival times are random, so every run is different.

```
[  1.97s][Plane-1] Plane-1: Requesting Landing.
[  1.98s][ATC] ATC: Landing Permission granted for Plane-1. Gate-1 assigned.  [Ground 1/3 | Docked 0/3 | Circling 0]
[  1.99s][ATC] ATC: Runway cleared for Plane-1 to land.
...
[ 32.51s][ATC] ATC:  Planes served            : 6
[ 32.51s][ATC] ATC: Total simulation time: 32.51s  |  Sanity check: PASSED
```

## What happens

Each plane lands, docks, swaps passengers, is cleaned and refuelled, then takes off.

- At most three planes can be on the ground. When the airport is full, a plane is refused, circles and asks again.
- Plane-6 is low on fuel. It gets the next free slot, ahead of any circling plane.
- When every plane has left, ATC checks that all gates are empty and prints the waiting times.

## How the threads work together

| Part | How it is protected |
| --- | --- |
| Request queue to ATC | `LinkedList` with `synchronized`, `wait()` and `notifyAll()` |
| Replies to planes | Each `Request` is its own monitor, so a plane only waits for its own answer |
| Runway | Fair `ReentrantLock` |
| Refuel truck | Fair `Semaphore` with one permit |
| Gates, statistics, log | `synchronized` methods |
| ATC's own state | Only the ATC thread touches it, so it needs no lock |

Planes, passengers, cleaning and refuelling all run as separate threads. The program does not use `ExecutorService` or `BlockingQueue`. A final `SHUTDOWN` request stops the ATC thread cleanly.

## Files

All in `src/asia_pacific_airport`:

- `Main`: creates the shared objects and starts the threads
- `AirTrafficControl`: the request queue and every decision
- `Plane`, `Passenger`, `CleaningTask`, `RefuelTask`: the working threads
- `Runway`, `GateManager`, `RefuelTruck`: the shared resources
- `Request`, `Statistics`, `Logger`: messages, results and output
