/**
 * Filename: Main.java
 * Author: Andrias Zelele
 * Date: 2026-02-18
 * <p>
 * Description:
 * Entry point for the orange-processing simulation. Starts multiple independent
 * Plants running in parallel, waits for shutdown, and prints per-plant and
 * total summary statistics. Includes a watchdog-style timeout and a thread
 * dump to prevent builds (e.g., ANT) from hanging indefinitely if a plant
 * fails to stop.
 * <p>
 * Usage:
 * java Main [plants] [seconds]
 * <p>
 * Example:
 * java Main 2 5
 * <p>
 * Assistance:
 * Javadoc documentation structure and refinement assisted by ChatGPT.
 */
public class Main {

    /**
     * Parses a positive integer from a string, returning a fallback if parsing fails
     * or if the value is not strictly positive. Prints feedback when invalid input
     * is detected so the user knows a default was used.
     *
     * @param s        the input string to parse
     * @param fallback the fallback value to use on failure
     * @param label    description of the value being parsed (e.g., "plants", "seconds")
     * @return a positive int from {@code s}, or {@code fallback} if invalid
     */
    private static int parsePositiveInt(String s, int fallback, String label) {
        try {
            int v = Integer.parseInt(s.trim());

            if (v <= 0) {
                System.out.println("Invalid " + label + " value. Defaulting to " + fallback);
                return fallback;
            }

            return v;

        } catch (Exception e) {
            System.out.println("Invalid " + label + " value. Defaulting to " + fallback);
            return fallback;
        }
    }

    /**
     * Prints a lightweight dump of all alive non-daemon threads.
     * Useful for debugging shutdown hangs without freezing the program forever.
     *
     * @param reason short explanation describing why the dump is being printed
     */
    private static void dumpNonDaemonThreads(String reason) {
        System.out.println("\n=== THREAD DUMP (" + reason + ") ===");
        for (Thread t : Thread.getAllStackTraces().keySet()) {
            if (t.isAlive() && !t.isDaemon()) {
                System.out.println(t.getName() + "  state=" + t.getState());
            }
        }
        System.out.println("=== END THREAD DUMP ===\n");
    }

    /**
     * Launches multiple plants and prints final processing totals.
     *
     * @param args command-line args: [plants] [seconds]
     * @throws Exception if the main thread is interrupted while awaiting shutdown
     */
    static void main(String[] args) throws Exception {
        System.out.println("RUNNING OUR VERSION - 2026-02-18");

        int plants  = (args.length >= 1) ? parsePositiveInt(args[0], 2, "plants")  : 2;
        int seconds = (args.length >= 2) ? parsePositiveInt(args[1], 5, "seconds") : 5;

        long runMs = seconds * 1000L;

        Plant[] plantArr = new Plant[plants];

        // Start plants with slightly different worker configs (shows parallel design)
        for (int i = 0; i < plants; i++) {
            int id = i + 1;
            int fetchW = 1;
            int peelW = (id % 2 == 0) ? 2 : 1;
            int juiceW = (id % 2 == 0) ? 1 : 2;
            int bottleW = 1;

            plantArr[i] = new Plant(id, runMs, fetchW, peelW, juiceW, bottleW);
            plantArr[i].start();
        }

        // Wait for all plants to stop, but don't hang forever.
        final long TIMEOUT_PER_PLANT_MS = 15_000;

        for (Plant p : plantArr) {
            p.awaitStop(TIMEOUT_PER_PLANT_MS);

            if (!p.isStopped()) {
                dumpNonDaemonThreads("Plant[" + p.getPlantId() + "] did not stop within timeout");
                System.out.println("Plant[" + p.getPlantId() + "] did not stop. Exiting to prevent hang.");
                return;
            }
        }

        // Summary totals
        long totalProvided = 0, totalFetched = 0, totalPeeled = 0, totalJuiced = 0, totalBottled = 0, totalDone = 0;

        System.out.println("\n======= Per-Plant Results =======");
        for (Plant p : plantArr) {
            PlantStats s = p.getStats();

            long provided = s.provided.sum();
            long fetched = s.fetched.sum();
            long peeled = s.peeled.sum();
            long juiced = s.juiced.sum();
            long bottled = s.bottled.sum();
            long done = s.done.sum();

            System.out.println("Plant[" + p.getPlantId() + "]: provided=" + provided
                    + ", fetched=" + fetched
                    + ", peeled=" + peeled
                    + ", juiced=" + juiced
                    + ", bottled=" + bottled
                    + ", done=" + done);

            totalProvided += provided;
            totalFetched += fetched;
            totalPeeled += peeled;
            totalJuiced += juiced;
            totalBottled += bottled;
            totalDone += done;
        }

        final int ORANGES_PER_BOTTLE = 3;
        long bottles = totalBottled / ORANGES_PER_BOTTLE;
        long waste = totalBottled % ORANGES_PER_BOTTLE;

        System.out.println("\n======= Juice Plant Processing Summary =======");
        System.out.println("Plants Running: " + plants);
        System.out.println("Run Time (seconds): " + seconds);
        System.out.println("----------------------------------------------");
        System.out.println("Total Oranges Provided:  " + totalProvided);
        System.out.println("Total Oranges Fetched:   " + totalFetched);
        System.out.println("Total Oranges Peeled:    " + totalPeeled);
        System.out.println("Total Oranges Juiced:    " + totalJuiced);
        System.out.println("Total Oranges Bottled:   " + totalBottled);
        System.out.println("Total Oranges DONE:      " + totalDone);
        System.out.println("----------------------------------------------");
        System.out.println("Bottles Created (3 oranges each): " + bottles);
        System.out.println("Oranges Wasted (leftover):        " + waste);
        System.out.println("==============================================");
    }
}