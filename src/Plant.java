/**
 * Filename: Plant.java
 * Author: Andrias Zelele
 * Date: 2026-02-18
 * <p>
 * Description:
 * Represents a single, independent orange-processing plant. Each Plant owns its
 * own stage queues, worker threads, and statistics. The Plant runs a producer
 * loop for a fixed duration, generating oranges into the FETCH queue, and then
 * shuts the pipeline down cleanly using poison-pill oranges.
 * <p>
 * Fix:
 * Ensures every worker at every stage stops by sending an appropriate number
 * of poison pills into EACH stage queue (not only the first queue).
 * <p>
 * Debug/Robustness:
 * Provides a timeout-based awaitStop() and an isStopped() flag so a caller (e.g., Main)
 * can detect potential hangs without blocking forever.
 * <p>
 * Assistance:
 * Javadoc documentation structure and refinement assisted by ChatGPT.
 */

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * A runnable producer/manager for an orange-processing plant.
 * <p>
 * The plant creates oranges for a fixed runtime and feeds them into a multi-stage
 * pipeline (FETCH → PEEL → JUICE → BOTTLE → DONE). Each stage is handled by a pool
 * of worker threads that consume from an input queue and publish to an output queue.
 * </p>
 */
public class Plant implements Runnable {

    /** Delay between producing oranges to avoid overwhelming the pipeline. */
    private static final int PRODUCTION_DELAY_MS = 40;

    /** Plant identifier used for thread naming and external reporting. */
    private final int plantId;

    /** Total runtime for the producer loop in milliseconds. */
    private final long runMs;

    // Independent queues per plant (NOT static)
    /** Queue feeding the FETCH stage. */
    private final BlockingQueue<Orange> qFetch = new LinkedBlockingQueue<>();
    /** Queue feeding the PEEL stage. */
    private final BlockingQueue<Orange> qPeel = new LinkedBlockingQueue<>();
    /** Queue feeding the JUICE stage. */
    private final BlockingQueue<Orange> qJuice = new LinkedBlockingQueue<>();
    /** Queue feeding the BOTTLE stage. */
    private final BlockingQueue<Orange> qBottle = new LinkedBlockingQueue<>();
    /** Queue holding completed oranges (DONE stage output). */
    private final BlockingQueue<Orange> qDone = new LinkedBlockingQueue<>();

    /** Statistics tracked for this plant across all stages. */
    private final PlantStats stats = new PlantStats();

    /** All worker threads owned by this plant. */
    private final List<Thread> workerThreads = new ArrayList<>();

    /** The producer thread that creates oranges for this plant. */
    private Thread plantThread;

    /** Number of workers assigned to the FETCH stage. */
    private final int fetchWorkers;
    /** Number of workers assigned to the PEEL stage. */
    private final int peelWorkers;
    /** Number of workers assigned to the JUICE stage. */
    private final int juiceWorkers;
    /** Number of workers assigned to the BOTTLE stage. */
    private final int bottleWorkers;

    /** Indicates whether all threads for this plant have stopped (used by watchdog logic). */
    private volatile boolean stopped = false;

    /**
     * Constructs a Plant with independent queues and configured worker counts.
     *
     * @param plantId        unique plant identifier
     * @param runMs          how long the producer should generate oranges (milliseconds)
     * @param fetchWorkers   number of FETCH-stage workers
     * @param peelWorkers    number of PEEL-stage workers
     * @param juiceWorkers   number of JUICE-stage workers
     * @param bottleWorkers  number of BOTTLE-stage workers
     */
    public Plant(int plantId, long runMs,
                 int fetchWorkers, int peelWorkers, int juiceWorkers, int bottleWorkers) {
        this.plantId = plantId;
        this.runMs = runMs;
        this.fetchWorkers = fetchWorkers;
        this.peelWorkers = peelWorkers;
        this.juiceWorkers = juiceWorkers;
        this.bottleWorkers = bottleWorkers;
    }

    /**
     * Starts all workers for each pipeline stage and then starts the producer thread.
     */
    public void start() {
        startWorkers("Fetcher", Orange.Stage.FETCH, qFetch, qPeel, fetchWorkers);
        startWorkers("Peeler", Orange.Stage.PEEL, qPeel, qJuice, peelWorkers);
        startWorkers("Juicer", Orange.Stage.JUICE, qJuice, qBottle, juiceWorkers);
        startWorkers("Bottler", Orange.Stage.BOTTLE, qBottle, qDone, bottleWorkers);

        plantThread = new Thread(this, "Plant[" + plantId + "]-Producer");
        plantThread.start();
    }

    /**
     * Creates and starts worker threads for a specific processing stage.
     *
     * @param role  human-readable role name used in thread naming
     * @param stage stage handled by these workers
     * @param in    input queue for the stage
     * @param out   output queue for the stage
     * @param count number of worker threads to create
     */
    private void startWorkers(String role, Orange.Stage stage,
                              BlockingQueue<Orange> in, BlockingQueue<Orange> out,
                              int count) {
        for (int i = 1; i <= count; i++) {
            Worker w = new Worker("Plant[" + plantId + "]-" + role + "-" + i, stage, in, out, stats);
            Thread t = new Thread(w, "Plant[" + plantId + "]-" + role + "-" + i);
            workerThreads.add(t);
            t.start();
        }
    }

    /**
     * Producer loop: generates oranges for a fixed duration, then initiates shutdown.
     * <p>
     * After production ends, poison pills are placed into each stage queue in counts
     * matching the number of workers for that stage, allowing all workers to exit cleanly.
     * </p>
     */
    @Override
    public void run() {
        long end = System.currentTimeMillis() + runMs;

        while (System.currentTimeMillis() < end) {
            try {
                qFetch.put(new Orange());
                stats.provided.increment();

                // Throttle production so workers can keep up
                Thread.sleep(PRODUCTION_DELAY_MS);

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        // Send poison pills to every stage queue so all workers can stop
        try {
            for (int i = 0; i < fetchWorkers; i++) qFetch.put(Orange.poisonPill());
            for (int i = 0; i < peelWorkers; i++) qPeel.put(Orange.poisonPill());
            for (int i = 0; i < juiceWorkers; i++) qJuice.put(Orange.poisonPill());
            for (int i = 0; i < bottleWorkers; i++) qBottle.put(Orange.poisonPill());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Waits up to {@code timeoutMs} for the plant producer and all workers to stop.
     * <p>
     * This method does not force-stop threads; it only joins for a bounded time.
     * It also updates {@link #isStopped()} based on whether all owned threads are dead.
     * </p>
     *
     * @param timeoutMs maximum time to wait (milliseconds)
     * @throws InterruptedException if the current thread is interrupted while waiting
     */
    public void awaitStop(long timeoutMs) throws InterruptedException {
        long end = System.currentTimeMillis() + timeoutMs;

        if (plantThread != null) {
            long remaining = end - System.currentTimeMillis();
            if (remaining > 0) plantThread.join(remaining);
        }

        for (Thread t : workerThreads) {
            long remaining = end - System.currentTimeMillis();
            if (remaining <= 0) break;
            t.join(remaining);
        }

        // Determine if fully stopped
        boolean allDead = (plantThread == null || !plantThread.isAlive());
        for (Thread t : workerThreads) {
            if (t.isAlive()) {
                allDead = false;
                break;
            }
        }
        stopped = allDead;
    }

    /**
     * Reports whether all owned threads (producer + workers) have terminated.
     *
     * @return true if fully stopped, false otherwise
     */
    public boolean isStopped() {
        return stopped;
    }

    /**
     * Returns this plant's identifier.
     *
     * @return plant ID
     */
    public int getPlantId() {
        return plantId;
    }

    /**
     * Returns the statistics for this plant.
     *
     * @return PlantStats instance
     */
    public PlantStats getStats() {
        return stats;
    }
}