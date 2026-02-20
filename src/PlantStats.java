/**
 * Filename: PlantStats.java
 * Author: Andrias Zelele
 * Date: 2026-02-18
 * <p>
 * Description:
 * Provides thread-safe counters for tracking orange-processing statistics
 * within a single plant. Uses LongAdder for high-concurrency environments
 * to reduce contention compared to traditional atomic counters.
 * <p>
 * Assistance:
 * Javadoc documentation structure and refinement assisted by ChatGPT.
 */

import java.util.concurrent.atomic.LongAdder;

/**
 * Holds statistical counters for each stage of the orange-processing pipeline.
 * <p>
 * Each counter represents the number of oranges processed at a specific stage.
 * LongAdder is used instead of AtomicLong to improve performance under heavy
 * multithreaded updates.
 * </p>
 */
public class PlantStats {

    /** Number of oranges produced by the plant (added to FETCH queue). */
    public final LongAdder provided = new LongAdder();

    /** Number of oranges processed in the FETCH stage. */
    public final LongAdder fetched = new LongAdder();

    /** Number of oranges processed in the PEEL stage. */
    public final LongAdder peeled = new LongAdder();

    /** Number of oranges processed in the JUICE stage. */
    public final LongAdder juiced = new LongAdder();

    /** Number of oranges processed in the BOTTLE stage. */
    public final LongAdder bottled = new LongAdder();

    /** Number of oranges that reached the DONE stage. */
    public final LongAdder done = new LongAdder();
}