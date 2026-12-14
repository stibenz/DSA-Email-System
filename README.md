# Automated Email Job Scheduling System (Group 7)

A Java Swing desktop app that simulates a **single-core email job scheduler**. You create email jobs
(manual, scheduled at an hour, or dependent on another job). A simulated hourly clock then moves them
through a queue, a BST schedule index and a priority max-heap, and runs them one at a time.

Every data structure is written by hand with plain arrays and our own node classes. The app uses no
`java.util` collections, no external JARs and no worker threads.

## Features

- **Scheduler view**: add, run, disable, edit and delete jobs; search by ID, schedule hour or name;
  filter by status; sort; a 13-column job table.
- **Live DSA tools**: live views of the FIFO incoming queue, the ready max-heap, the dependency DAG
  with its DFS order, and the schedule BST.
- **Activity history**: every event, shown oldest or newest first.
- **Clock controls**: `+1 Hr`, `Live` (one hour every 2 seconds), `Run All`, `Undo`, `Presets`, `Reset`.
- **Safety rules**: circular dependencies are blocked, a job can't run before its prerequisite
  completes, a job with no recipient fails, and only one job runs at a time.

## Job lifecycle

```
PENDING → READY → RUNNING → COMPLETED
   └────────┴──────── CANCELLED (Disable, send failure, or cancelled prerequisite)
```

The clock starts at **Day 1, Hour 8 (8:00 AM)**. Each step runs one hour:

1. Jobs in the incoming queue move into the schedule BST.
2. Jobs due this hour become READY and enter the heap, if their prerequisite has completed.
3. If the core is idle, the highest-priority job is dispatched.
4. The running job works for one hour.

## Data structures used

| Topic | Class (`dsa/`) | Used for |
|---|---|---|
| Arrays, Heaps | `EmailPriorityHeap` | Ready queue, picking the highest priority first |
| Queues | `IncomingEmailQueue` (circular array) | New jobs in arrival order |
| Hashing | `EmailJobHashTable` (separate chaining) | O(1) lookup by job ID |
| Trees | `ScheduledTickBST` | Index by schedule hour, range search |
| Graphs | `EmailDependencyGraph` | "Requires" dependencies |
| DFS, Recursion | `CycleDetector` | Blocking circular dependencies, dependency order |
| Sorting | `EmailMergeSorter` | Stable sort of the job table |
| Stacks | `UndoActionStack` | Undo |
| Linked Lists | `ExecutionHistoryList` (doubly linked) | Activity history |
| Greedy | `EmailSchedulerEngine.stepHour` | Priority-first dispatch |

See **[DSA_ALGORITHMS.md](DSA_ALGORITHMS.md)** for the full design, pseudocode and Big-O analysis.

## Project structure

```
src/com/group7/emailscheduler/
├── Main.java          entry point (starts the Swing UI)
├── SelfTest.java      assert-style checks for the structures and the engine
├── model/             EmailJob, JobStatus, UndoRecord, SimulationMetrics
├── dsa/               hand-written data structures and algorithms
├── engine/            EmailSchedulerEngine (simulation), PresetEmailJobs (sample data)
└── ui/                Swing views, dialogs, theme and custom components
```

## Requirements

- JDK 21 (the Eclipse project targets JavaSE-21)

## Build and run

**Eclipse:** import it as an existing project, then run `com.group7.emailscheduler.Main`.

**Command line** (from the project root):

```bash
javac -d bin $(find src -name "*.java")
java -cp bin com.group7.emailscheduler.Main       # launch the app
java -cp bin com.group7.emailscheduler.SelfTest   # run the self-checks; prints "ALL n CHECKS PASSED"
```

On Windows PowerShell, compile with:

```powershell
javac -d bin (Get-ChildItem -Recurse src -Filter *.java).FullName
```

## Quick demo

1. Launch the app. It starts empty.
2. Click **Presets** to load sample jobs: manual, scheduled, and a dependency chain
   (Billing Notice → Payment Receipt → Thank-you).
3. Click **+1 Hr** or turn on **Live** to watch jobs move through the queue, BST and heap in **Live DSA Tools**.
4. Check **Activity History** for the event log, and use **Undo** to reverse the last action.
