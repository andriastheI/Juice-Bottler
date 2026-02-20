/**
 * Filename: Orange.java
 * Author: Andrias Zelele
 * Date: 2026-02-18
 * <p>
 * Description:
 * Models an orange moving through a multistage processing pipeline
 * (FETCH → PEEL → JUICE → BOTTLE → DONE). Each orange progresses
 * through defined stages with simulated processing time and supports
 * a poison-pill mechanism used for safely shutting down worker threads.
 * <p>
 * Assistance:
 * Javadoc documentation structure and refinement assisted by ChatGPT.
 */

import java.util.concurrent.atomic.AtomicInteger;

/**
 * Represents an orange object processed by concurrent worker threads.
 * Each orange has a unique ID, a current processing stage, and may act
 * as a poison pill to signal thread termination.
 */
public class Orange {

    /**
     * Enumeration representing the processing stages of an orange.
     * Each stage includes a simulated processing time in milliseconds.
     */
    public enum Stage {
        FETCH(15),
        PEEL(38),
        JUICE(29),
        BOTTLE(17),
        DONE(1);

        /** Simulated processing time (milliseconds) for this stage. */
        public final int timeMs;

        /**
         * Constructs a processing stage with its associated work time.
         *
         * @param timeMs the simulated work duration in milliseconds
         */
        Stage(int timeMs) {
            this.timeMs = timeMs;
        }

        /**
         * Returns the next stage in the pipeline.
         *
         * @return the next Stage
         */
        public Stage next() {
            return switch (this) {
                case FETCH -> PEEL;
                case PEEL -> JUICE;
                case JUICE -> BOTTLE;
                case BOTTLE -> DONE;
                case DONE -> DONE;
            };
        }
    }

    /** Atomic counter used to assign unique IDs to oranges safely across threads. */
    private static final AtomicInteger NEXT_ID = new AtomicInteger(1);

    /** Unique identifier for the orange. */
    private final int id;

    /** Current processing stage. */
    private Stage stage;

    /** Indicates whether this orange is a poison pill. */
    private final boolean poison;

    /**
     * Constructs a normal orange starting at the FETCH stage.
     */
    public Orange() {
        this.id = NEXT_ID.getAndIncrement();
        this.stage = Stage.FETCH;
        this.poison = false;
    }

    /**
     * Private constructor used internally to create a poison-pill orange.
     *
     * @param poison true if this orange is a poison pill
     */
    private Orange(boolean poison) {
        this.id = -1;
        this.stage = Stage.DONE;
        this.poison = poison;
    }

    /**
     * Factory method that creates a poison-pill orange.
     * Used to signal worker threads to terminate gracefully.
     *
     * @return a poison-pill Orange
     */
    public static Orange poisonPill() {
        return new Orange(true);
    }

    /**
     * Checks whether this orange is a poison pill.
     *
     * @return true if poison pill, false otherwise
     */
    public boolean isPoison() {
        return poison;
    }

    /**
     * Returns the unique ID of the orange.
     *
     * @return the orange ID
     */
    public int getId() {
        return id;
    }

    /**
     * Returns the current processing stage.
     *
     * @return the current Stage
     */
    public Stage getStage() {
        return stage;
    }

    /**
     * Advances the orange exactly one stage in the pipeline.
     * Simulates work based on the stage processing time.
     *
     * @throws IllegalStateException if the orange is already DONE
     */
    public void processOneStep() {
        if (poison) return;
        if (stage == Stage.DONE) {
            throw new IllegalStateException("Orange already DONE");
        }
        doWork(stage.timeMs);
        stage = stage.next();
    }

    /**
     * Simulates work by pausing the current thread.
     *
     * @param ms duration in milliseconds
     */
    private void doWork(int ms) {
        try {
            Thread.sleep(Math.max(1, ms));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}