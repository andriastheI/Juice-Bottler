# JuiceBottler — Multi-Plant Orange Processing Simulation

## Author
**Andrias Zelele**  
Carroll College — Computer Science / Data Science  
Documentation structure assisted by ChatGPT

---

## Purpose of the Project
The purpose of this project is to demonstrate a **multi-threaded pipeline simulation** using Java concurrency concepts.
The program models multiple independent juice plants processing oranges through several stages:

**FETCH → PEEL → JUICE → BOTTLE → DONE**

The project focuses on:
- Thread-safe design
- Producer/consumer pipelines
- Independent plant execution
- Clean thread shutdown using poison pills
- Robust ANT-based build and execution

This assignment demonstrates how concurrency, synchronization, and structured worker roles can be applied to a real-world style processing workflow.

---

## Project Overview
JuiceBottler simulates an orange-processing factory where **multiple independent plants** run in parallel.
Each plant owns its own queues, workers, and statistics. Workers process oranges one stage at a time and forward
them through the pipeline until completion.

At the end of execution, the program prints:
- Per-plant totals
- Overall totals
- Bottles created (3 oranges per bottle)
- Remaining waste oranges

---

## How This Meets the Rubric

### Multiple Plants (Independent)
- Each `Plant` instance has its own queues and `PlantStats` object.
- No static shared processing queues exist.
- Plants run fully independently.

### Multiple Workers (Different Tasks)
Each plant launches worker pools for different stages:
- Fetchers
- Peelers
- Juicers
- Bottlers

Each worker handles exactly one stage.

### Thread Safety
Thread-safe components used:
- `BlockingQueue` for pipeline communication
- `LongAdder` for concurrent counters
- `AtomicInteger` for orange IDs
- Poison-pill shutdown pattern
- Timeout-based forwarding to avoid deadlocks

### Summary Output
The program prints correct totals and derived values:
- Bottles created
- Waste oranges
- Per-plant statistics

### Invalid Input Handling
Command-line inputs are validated.
Invalid values fall back to defaults safely.
(Recommended improvement: print feedback when defaults are used.)

---

## How to Run (Using ANT — REQUIRED)

### Requirements
- Java JDK installed (Java 17+ recommended)
- Apache Ant installed
- Run commands from project root (where `build.xml` is located)

Verify installation:
```bash
java -version
ant -version
```

### Run the Program
```bash
ant clean
ant run
```

ANT will:
1. Compile source files
2. Create `dist/JuiceBottler.jar`
3. Run the program with arguments defined in `build.xml`

### Changing Run Arguments
Edit the `<arg>` values inside `build.xml`:

```xml
<java jar="${jarfile}" fork="true">
    <arg value="2"/>   <!-- plants -->
    <arg value="5"/>   <!-- seconds -->
</java>
```

---

## Challenges Faced and Overcome

### 1. Worker Threads Hanging During Shutdown
**Problem:** Workers waiting on `queue.take()` could block forever when production stopped.  
**Solution:** Implemented a poison-pill orange that signals workers to terminate gracefully.

### 2. Downstream Workers Not Stopping
**Problem:** Initially only the first queue received poison pills, leaving later-stage workers running indefinitely.  
**Solution:** Inserted poison pills into **each stage queue**, matching worker counts.

### 3. Potential Deadlocks During Shutdown
**Problem:** Using `out.put()` could block if downstream queues stalled.  
**Solution:** Created a `safePut()` method using timed `offer()` retries to prevent deadlocks.

### 4. ANT Builds Hanging Forever
**Problem:** If threads failed to terminate, ANT would never finish running.  
**Solution:** Added watchdog logic using `awaitStop()` and thread-dump diagnostics in `Main`.

These challenges improved the program’s robustness, stability, and concurrency design.

---

## Project Structure
```
JuiceBottler/
├── src/
│   ├── Main.java
│   ├── Plant.java
│   ├── Worker.java
│   ├── Orange.java
│   └── PlantStats.java
├── build.xml
└── README.md
```

---

## UML Diagram
A UML class diagram is included in the project submission (PlantUML export recommended).

Relationships:
- `Main` starts Plants
- `Plant` owns Workers and PlantStats
- `Worker` processes Orange stages
- `Orange` contains Stage enum

---

## Sources / Citations
External code copied: **None**  
Conceptual references:
- Java Concurrency utilities (`BlockingQueue`, `LongAdder`, `AtomicInteger`)
- Poison-pill shutdown pattern (design concept)

---
