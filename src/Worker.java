/**
 * Filename: Worker.java
 * Author: Andrias Zelele
 * Date: 2026-02-18
 * <p>
 * Description:
 * Represents a worker thread responsible for exactly one stage of the orange
 * processing pipeline. The worker continuously takes oranges from an input queue,
 * processes exactly one step, and forwards them to an output queue.
 * <p>
 * Shutdown Behavior:
 * Uses poison-pill oranges to stop gracefully (avoids hanging on blocking take()).
 * When a poison pill is received, it is forwarded downstream so other workers
 * and later stages can also terminate cleanly.
 * <p>
 * Fixes:
 * - Properly forwards poison pills so downstream stages can stop.
 * - Exits cleanly when interrupted and preserves interrupt status.
 * <p>
 * Robustness:
 * Uses a timeout-based safePut() (offer with retry) to avoid rare shutdown deadlocks
 * where a downstream queue is blocked/stuck.
 * <p>
 * Assistance:
 * Javadoc documentation structure and refinement assisted by ChatGPT.
 */

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * A pipeline worker that processes oranges for a single {@link Orange.Stage}.
 * <p>
 * Workers consume oranges from an input queue, validate stage correctness,
 * perform one processing step, update per-plant statistics, and forward the
 * orange to the next stage queue.
 * </p>
 */
public class Worker implements Runnable {

    /**
     * Human-readable worker name (used for error messages / debugging).
     */
    private final String name;

    /**
     * The single stage this worker is responsible for handling.
     */
    private final Orange.Stage stageHandled;

    /**
     * Input queue for this stage.
     */
    private final BlockingQueue<Orange> in;

    /**
     * Output queue to the next stage.
     */
    private final BlockingQueue<Orange> out;

    /**
     * Shared stats object for this plant.
     */
    private final PlantStats stats;

    /**
     * Constructs a worker for a specific pipeline stage.
     *
     * @param name         worker name used for debugging/errors
     * @param stageHandled the stage this worker processes
     * @param in           input queue for oranges entering this stage
     * @param out          output queue for oranges leaving this stage
     * @param stats        shared plant statistics counters
     */
    public Worker(String name,
                  Orange.Stage stageHandled,
                  BlockingQueue<Orange> in,
                  BlockingQueue<Orange> out,
                  PlantStats stats) {
        this.name = name;
        this.stageHandled = stageHandled;
        this.in = in;
        this.out = out;
        this.stats = stats;
    }

    /**
     * Worker loop: blocks waiting for oranges, processes exactly one step,
     * then forwards to the next queue.
     * <p>
     * If a poison pill is received, it is forwarded downstream and the worker exits.
     * If interrupted, the worker exits cleanly and preserves interrupt status.
     * </p>
     */
    @Override
    public void run() {
        try {
            while (!Thread.currentThread().isInterrupted()) {

                Orange o = in.take(); // blocks until work arrives

                // Shutdown signal (poison pill)
                if (o.isPoison()) {
                    // Forward the poison pill so other workers and downstream stages can stop.
                    safePut(out, o);
                    return;
                }

                // Safety check: enforce stage correctness
                if (o.getStage() != stageHandled) {
                    throw new IllegalStateException(
                            name + " got wrong stage. Expected " + stageHandled + " but got " + o.getStage()
                    );
                }

                // Process exactly one step
                o.processOneStep();

                // Update per-stage stats after successful advance
                switch (stageHandled) {
                    case FETCH -> stats.fetched.increment();
                    case PEEL -> stats.peeled.increment();
                    case JUICE -> stats.juiced.increment();
                    case BOTTLE -> stats.bottled.increment();
                    default -> { /* no-op */ }
                }

                // Track completion when reaching DONE
                if (o.getStage() == Orange.Stage.DONE) {
                    stats.done.increment();
                }

                safePut(out, o);
            }
        } catch (InterruptedException e) {
            // Preserve interrupt and exit
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Forwards an orange to the next queue using a bounded wait.
     * <p>
     * This is safer than {@code queue.put()} during shutdown because it avoids
     * blocking forever if downstream threads are stuck or the queue is not draining.
     * </p>
     *
     * @param queue  the queue to forward into
     * @param orange the orange to forward
     * @throws InterruptedException if interrupted while retrying
     */
    private void safePut(BlockingQueue<Orange> queue, Orange orange) throws InterruptedException {
        while (!queue.offer(orange, 250, TimeUnit.MILLISECONDS)) {
            if (Thread.currentThread().isInterrupted()) {
                throw new InterruptedException("Interrupted while forwarding to next queue");
            }
        }
    }
}