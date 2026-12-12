# DSA_ALGORITHMS.md — Automated Email Job Scheduling System (Group 7)

This document describes the code that is in `src/` now. Every class name, package and method
below exists in the workspace. All data structures are written by hand with plain arrays and
our own node classes. The scheduler uses no `java.util` collections, no external JARs, no
threads of its own (no parallel processing) and runs as one local JVM (no distributed computing).

Notation: **n** = jobs, **h** = BST height, **V / E** = graph vertices / edges, **W** = knapsack
hour budget, **T** = simulated hours, **k / m** = number of matches returned, **q** = jobs in
the arrival queue.

---

## 0. Final DSA lineup (official rubric topics)

The system uses **14 of the 16 official topics**. Each one solves a problem the user can see:

| # | Rubric topic | Java class | Where you see it | Why it was chosen |
|---|---|---|---|---|
| 1 | **Arrays** | `GanttTimelineArray` (also backs the heap and the queue) | Gantt Chart | Hours are dense integers, so a direct index is O(1) with no search |
| 2 | **Linked Lists** | `ExecutionHistoryList` (doubly linked); also hash chains, undo stack, adjacency lists | Activity History | O(1) append and walking both directions without copying |
| 3 | **Stacks** | `UndoActionStack` | Undo button | Undo reverses the newest action first, which is exactly LIFO |
| 4 | **Queues** | `IncomingEmailQueue` (circular array) | Incoming FIFO Queue panel | New jobs are indexed in arrival order; O(1) with no shifting |
| 5 | **Recursion** | `CycleDetector` DFS, `EmailMergeSorter`, `ScheduledTickBST` | Requires check, Sort by, Search by Schedule | Each problem splits into a smaller copy of itself (subgraph, half array, subtree) |
| 6 | **Searching** | `EmailJobHashTable.get`, `ScheduledTickBST.search / rangeQuery`, linear search in `searchByName` / `filterByStatus` | Search by ID / Schedule / Name, Filter by Status | Each search uses the cheapest method its key allows |
| 7 | **Sorting** | `EmailMergeSorter` (merge sort), `insertionSort` for Order tie-breaks | Sort by | Stable O(n log n) in every case; insertion sort is fastest on tiny, nearly sorted groups |
| 8 | **Hashing** | `EmailJobHashTable` (separate chaining) | Run / Disable / Edit / Delete, Search by ID | O(1) average lookup instead of scanning every job |
| 9 | **Trees** | `ScheduledTickBST` | Schedule Index (BST) panel, due-hour check every hour | The in-order walk returns jobs already sorted by hour |
| 10 | **Heaps** | `EmailPriorityHeap` | Ready Max-Heap panel, Order column (NEXT, #2, ...) | O(log n) highest-priority pick instead of re-sorting each hour |
| 11 | **Graphs** | `EmailDependencyGraph` | Dependency Graph (DAG) panel, Requires dropdown | Adjacency list is O(V + E), far smaller than a matrix |
| 12 | **BFS / DFS** | `CycleDetector` (recursive 3-colour DFS) | "Circular dependency blocked" message, DFS dependency order | A back edge in DFS is exactly a cycle; one linear pass |
| 13 | **Dynamic Programming** | `EmailQuotaOptimizer` (0/1 knapsack table) | Knapsack Quota Optimizer | Exact best subset in O(n·W) instead of O(2ⁿ) |
| 14 | **Greedy Algorithms** | `EmailSchedulerEngine.stepHour` dispatch + `EmailPriorityHeap` | The job that becomes RUNNING (Dispatcher) | Priority-first is the scheduling policy; each choice is O(log n) |

**Not used: Dijkstra and MST (Prim / Kruskal).** Dependencies are unweighted "must finish first"
edges, and each job has at most one prerequisite. There is no edge weight to minimise, no
shortest path to find and no spanning tree to build, so forcing either algorithm in would add code
with no visible purpose.

Every topic above appears on the **DSA Guide** tab as a card with the Java class, its role, the
justification, its Big-O and a live element count from `EmailSchedulerEngine.getStructureSizes()`.

---

## 1. System overview and architecture

```
 Swing desktop UI: com.group7.emailscheduler.ui (javax.swing / java.awt only, dark slate theme)
   MainFrame (1360×820 JFrame, CardLayout) · all engine calls on the Event Dispatch Thread
   SidebarPanel (WEST): 64px icon rail, widens to 225px on hover (javax.swing.Timer);
                        brand logo = full System Reload · Group 7 · 4 nav buttons (Graphics2D VectorIcon)
   TopNavbarPanel (NORTH, pinned): left = view badge · +1 Hr · Live · Run All · Undo (n) · Presets · Reset
                                   right = Status (IDLE / RUNNING (EM-xxx)) · Day • Hr clock · Up Next
   SchedulerViewPanel   summary · Add Email Job (Hide/Show) · search by ID / Schedule / Name ·
                        Filter by Status · Sort by · Run | Disable | Edit | Delete · 13-column JTable
   LiveDsaToolsPanel    FIFO queue · Max-heap · DAG + DFS dependency order · Schedule BST · Gantt · Knapsack
   HistoryViewPanel     Activity History (ExecutionHistoryList, oldest/newest first)
   DsaGuidePanel        one card per rubric topic, live count from engine.getStructureSizes()
   EditJobDialog (modal) · warnings for blocked actions in JOptionPane · results in the bottom bar
        │  direct Java method calls
        ▼
        ▼
 com.group7.emailscheduler.engine.EmailSchedulerEngine  (one simulated core, one hour per step)
   IncomingEmailQueue ──drain──► ScheduledTickBST ──promote due──► EmailPriorityHeap ──dispatch──► running job
   EmailJobHashTable (id → job)        EmailDependencyGraph + CycleDetector (Requires / DFS)
   UndoActionStack (Undo)              ExecutionHistoryList (Activity History view)
   GanttTimelineArray (Gantt)          EmailMergeSorter (Sort)   EmailQuotaOptimizer (Knapsack)
```

**Clock.** Time is counted in whole hours. The engine keeps `currentHour` (0–23) and `dayCount`
(Day 1, Day 2, …), starting at **Day 1, Hour 8 (8:00 AM)** (`EmailSchedulerEngine.START_HOUR`).
After hour 23 the clock wraps to hour 0 of the next day. An Automatic job is scheduled at a clock
hour from 0 to 23 (`scheduledHour`), and a Manual job stores `-1`. Start, Finish and History
times are absolute hours, `now() = (dayCount − 1)·24 + currentHour`. This keeps the arithmetic
simple across midnight: **Finish − Start = Duration**. For example, a 2-hour job that starts at
Hour 8 works through hours 8 and 9 and finishes at Hour 10. The UI shows every hour as
"Hour 13 (1:00 PM)" and adds "Day N" from Day 2 on. **+1 Hr** (Advance +1 Hour) runs one `stepHour()`.
**Live: ON** (Live Clock) calls `stepHour()` once every 2 real seconds from a `javax.swing.Timer`, which fires on
the Event Dispatch Thread, so it is still single-core and sequential (no worker threads).

**Single-core execution.** The Swing UI calls the engine only on the Event Dispatch Thread (button
handlers and the Live `javax.swing.Timer`), and every public engine method is `synchronized`. At most one
job is `RUNNING`, and once a job starts it runs until it finishes (non-preemptive).

**Job lifecycle** (`model.JobStatus`): `PENDING → READY → RUNNING → COMPLETED`, and any
non-terminal job can become `CANCELLED`.

* **PENDING**: the job waits for its scheduled hour, for a manual **Run** (Schedule = Manual, stored as `-1`), or for its prerequisite to finish.
* **READY**: the job is in `EmailPriorityHeap` and waits for the core.
* **CANCELLED**: the user pressed **Disable**, or the job was dispatched (or Run) with no recipient address (**Send Fail**, history event `SEND FAILED`), or the prerequisite was cancelled.

**One simulated hour** (`EmailSchedulerEngine.stepHour()`):

```
stepHour():
  if elapsedHours ≥ MAX_HOURS: reject                                   // 500-hour session cap
  undoStack.clear()
  (a) while incoming not empty: hourIndex.insert(incoming.dequeue())     // FIFO → BST
  (b1) for j in hourIndex.search(currentHour): if j PENDING: j.due ← true // BST exact-hour lookup (Manual = -1 never matches)
  (b2) for each job j that is PENDING and due:
         pre ← table.get(j.dependsOn)
         if pre is CANCELLED: cancel(j)
         else if pre is null or COMPLETED: j.status ← READY; readyHeap.insert(j)
         // otherwise j stays PENDING (due) until its prerequisite completes
  (c) while core idle and heap not empty:
        next ← readyHeap.extractMax()
        if no recipient: cancel(next) as SEND FAILED; continue          // Start/Finish stay "-"
        running ← next; RUNNING
        if next.startHour = -1: next.startHour ← now()                    // set once, never overwritten
        history "STARTED"
  (d) if running: gantt.record(elapsedHours, id); remainingHours ← max(0, remainingHours − 1)
        if remainingHours = 0: COMPLETED; finishHour ← now() + 1; history "COMPLETED"
             for d in graph.dependentsOf(id): if d PENDING and due → READY, heap.insert(d)
      else gantt.record(elapsedHours, IDLE)                               // idle hours are allowed
  (f) elapsedHours++; currentHour++; if currentHour = 24: currentHour ← 0; dayCount++
```

Rules for the hour fields:
* **Create:** Rem = Duration, Start = Finish = −1.
* **Edit** (PENDING or READY jobs only): Rem is reset to the new Duration, and Start and Finish
  stay −1. If the schedule hour changes, `due` is cleared, so the job waits for the new hour.
* **Reset** (`reset`): erases every job.
* An hour that has already passed today means that hour **tomorrow**. Example: hour 0 means
  12:00 AM on the next day.

`isFinished()` is true when nothing can progress without the user. No job is READY or RUNNING,
and every PENDING job is either Manual or waits, through its prerequisite chain, on a Manual job.
An Automatic job always counts as able to progress, because its hour comes round within 24 hours.
**Run All** (`runAll()`) steps until `isFinished()` is true or the 500-hour cap is reached. The
Live Clock and **Advance +1 Hour** keep stepping even when the system is idle.

**User actions** (selected-row action bar):

| Action | Engine method | Structures touched |
|---|---|---|
| Add | `createJob` | hash table put, graph vertex + DFS-checked edge, FIFO enqueue, undo push, history |
| Run (manual bypass) | `manualBypassRun` | guard checks, then removed from queue / BST / heap and made the RUNNING job; undo push; history `MANUAL BYPASS RUN` |
| Disable | `disableJob` | removed from queue / BST / heap / core, CANCELLED, undo push, history `DISABLED` |
| Edit | `editJob` | DFS-checked edge swap, BST re-key, heap re-insert, undo push, history `EDITED` |
| Delete | `deleteJob` | removed from hash table, job list, queue, BST, heap and graph; undo push; history `DELETED` (refused while another job requires it) |
| Filter by Status | `EmailSchedulerEngine.filterByStatus` (Scheduler view toolbar) | none: it reads a copy of the list |
| Reset | `reset` (navbar Reset after a confirmation dialog, or the brand logo's System Reload) | calls `clear()` on all eight structures; core IDLE; next id EM-101; clock Day 1, Hour 8 |
| Load Presets | `loadPresets` (navbar Presets) | 8 `createJob` calls, then the presets' undo records are popped; history `PRESETS` |

**Startup, Reset and Load Presets.**
* **Startup.** The system starts **empty**: 0 jobs, core IDLE, Day 1, Hour 8 (8:00 AM).
  `new EmailSchedulerEngine()` only calls `reset()`.
* **Reset** returns to that same blank state. It never reloads presets.
* **Load Presets** (`PresetEmailJobs.load`) adds the sample jobs at the *current* hour, so a
  scheduled preset with offset +2 lands 2 hours from now. It covers three kinds of job:
  * Manual;
  * Automatic (Scheduled Time);
  * Automatic (Event Dependency), the chain Billing Notice → Payment Receipt → Thank-you.

  Each preset gets the next free id from the hash-table check in `createJob`, and each dependency
  uses the id *returned* by the job it depends on. Loading presets after your own jobs, or loading
  them twice, therefore never collides or links to the wrong job.

  Presets are a bulk demo action, so they are removed with Reset, not Undo. Their undo records are
  popped, and the user's earlier undo records stay intact.

Every structure works correctly when it is empty: the heap projection, the BST walks, the DFS,
the Gantt compression, the history walks, the knapsack and the filter all return empty results.
`SelfTest.emptySystem` checks this at startup and again after Reset, including idle steps on an
empty system.

**Manual Run = priority-queue and schedule bypass** (`EmailSchedulerEngine.manualBypassRun`). The
checks run in this order, and a failed check changes nothing:

1. **Job state.** A job that is RUNNING, COMPLETED or CANCELLED cannot run, and the user gets a
   friendly explanation in a warning dialog (`IllegalStateException`).
2. **Dependency guard.** The engine looks up the prerequisite in `EmailJobHashTable` (O(1)
   average). If it is not COMPLETED, the run is blocked with a warning dialog (`IllegalArgumentException`):
   *"Cannot run EM-102 yet: required dependency EM-101 - Meralco Billing Notice must be COMPLETED first."*
3. **Single core must be idle.** If another job is RUNNING, the run is blocked with a warning dialog (`IllegalStateException`):
   *"System is currently busy running EM-108. Wait for it to finish or advance the clock before
   running another job."* This is how the no-parallel-processing rule is enforced.
4. **Bypass.** The engine pushes an `UndoRecord` (type `RUN`), then calls `unindex(job)`:
   * `incoming.removeById` takes the job out of the arrival queue, or else
     `ScheduledTickBST.delete` takes it out of the BST;
   * `EmailPriorityHeap.removeById` takes it out of the heap if it was READY.

   The job then becomes the `running` job with status RUNNING, and `startHour ← now()` if it was
   −1. History records `MANUAL BYPASS RUN`. Because the job is no longer in any queue or index,
   it can never be dispatched twice. It works one hour per step. When it completes,
   `graph.dependentsOf` unlocks its children, and on the next hour the dispatcher goes back to
   `readyHeap.extractMax()`.

Undoing a bypass frees the core and puts the job back where it was (queue or BST, plus the heap
if it was READY), with Start reset to −1.
| Undo | `undo` | stack pop, then reverse the recorded action; history `UNDO` |

---

## 2. Inventory of implemented data structures and algorithms

All of these live in package `com.group7.emailscheduler.dsa` (`src/com/group7/emailscheduler/dsa/`).

### 2.1 Hash table (separate chaining): `EmailJobHashTable`
**File:** `dsa/EmailJobHashTable.java`
**Rubric topics:** Hashing, Searching

**Role.** The primary index from job id to `EmailJob`. Every Run, Disable, Edit and Delete
starts with `table.get(id)`. **Search by ID** calls `searchById` and goes straight to it, and so
does duplicate-id rejection on create.

**Why this structure.** Lookup by id is the most frequent operation, and a hash table makes it
O(1) on average. A sorted array would need O(log n) per search and O(n) per insert. A linked
list needs O(n). Chaining is simpler than open addressing, and deletion works without tombstones.

**Pseudocode** (from `put`, `get`, `rehash`):
```
indexFor(key, cap) = (key.hashCode() & 0x7fffffff) mod cap
put(key, job):
  if containsKey(key): return false             // duplicate ids rejected
  if size + 1 > 0.75 · buckets.length: rehash()
  i ← indexFor(key); buckets[i] ← new Node(key, job, buckets[i]); size++
get(key):
  for n in chain buckets[indexFor(key)]: if n.key = key: return n.value
  return null
rehash(): new array of 2·cap; relink every node into its new bucket
```
**Complexity.** `put`, `get`, `containsKey`, `remove`: O(1) average, O(n) worst case (all keys in
one chain). `rehash`, `values`: O(n + capacity). Space: O(n + capacity).

### 2.2 Binary max-heap (priority queue): `EmailPriorityHeap`
**File:** `dsa/EmailPriorityHeap.java`
**Rubric topics:** Heaps, Greedy Algorithms

**Role.** Holds the READY jobs. On each dispatch the single core takes `extractMax()`. Order:
higher **priority** first, then earlier **scheduledHour**, then smaller **id** (`higher(a, b)`).
`removeById(id)` takes one job out from any position while keeping the max-heap property. It
is used by the **manual bypass run**, so a READY job that is started by hand is never extracted
a second time, and also by Disable, Edit, Delete and Undo.

**Why this structure.** The scheduler always needs "the most important ready job next". A heap
gives O(log n) insert and extract. A sorted list would cost O(n) per insert, and an unsorted
array O(n) per extract. An array-backed heap needs no pointers, because the children of `i`
are at `2i+1` and `2i+2`.

**Pseudocode:**
```
insert(job): grow array ×2 if full; heap[size] ← job; siftUp(size++)
extractMax(): top ← heap[0]; heap[0] ← heap[--size]; siftDown(0); return top
siftUp(i):   while i > 0 and higher(heap[i], heap[parent(i)]): swap; i ← parent(i)
siftDown(i): loop: best ← the higher of i, 2i+1, 2i+2; if best = i stop; swap; i ← best
removeById(id): linear find i; heap[i] ← heap[--size]; siftUp(i); siftDown(i)   // bypass Run / Disable / Edit / Undo
               // the moved last element may be bigger than its new parent or smaller than its children: sifting both ways restores order
projectedOrder():                                  // non-destructive "what runs next" preview
  copy ← new EmailPriorityHeap; copy.heap ← arraycopy(heap[0..size)); copy.size ← size
  for i in 0..size-1: out[i] ← copy.extractMax()   // the live heap is never touched
  return out
```
**Complexity.** `insert`: O(log n) amortized. `extractMax`: O(log n). `peek`: O(1).
`removeById` and `contains`: O(n). `projectedOrder`: O(n log n) time and O(n) space, for n
extractMax calls on the copy. Space: O(n).

**Why copy-extraction for the preview.** The raw heap array is only *partially* ordered. Index 1
is not necessarily the second job to run. Popping a copy uses the exact same `higher(a, b)`
comparison as the real dispatcher (priority DESC, then earlier scheduleHour, then smaller id),
so the predicted order can never disagree with the actual dispatch order. It also leaves the
live heap and the scheduler state unchanged.

### 2.3 Circular-array FIFO queue: `IncomingEmailQueue`
**File:** `dsa/IncomingEmailQueue.java`
**Rubric topics:** Queues, Arrays

**Role.** New jobs arrive here (`createJob`). At the start of each `stepHour()`, the queue is drained
in arrival order into the schedule BST. The UI shows it as "Incoming FIFO Queue".

**Why this structure.** Arrivals must be processed first-come-first-served. A circular array
gives O(1) enqueue and dequeue without shifting elements, and it doubles its capacity when full.

**Pseudocode:**
```
enqueue(job): if size = cap: resize(2·cap); data[(head + size) mod cap] ← job; size++
dequeue():    job ← data[head]; data[head] ← null; head ← (head + 1) mod cap; size--; return job
removeById(id): find offset i; shift the later elements one slot toward head; size--   // Disable / Edit / Delete
```
**Complexity.** `enqueue`: O(1) amortized. `dequeue` and `peek`: O(1). `removeById`, `contains`
and `toIdArray`: O(n). Space: O(n).

### 2.4 Linked-list stack: `UndoActionStack` (with `model.UndoRecord`)
**File:** `dsa/UndoActionStack.java`, `model/UndoRecord.java`
**Rubric topics:** Stacks, Linked Lists

**Role.** Backs the **Undo** button. Each CREATE, RUN, DISABLE, EDIT or DELETE pushes an
`UndoRecord`, a snapshot of every mutable job field plus whether the job was in the arrival
queue. `undo()` pops the most recent record and reverses it. The stack is cleared on every
simulation step.

**Why this structure.** Undo is last-in-first-out by definition. A singly linked stack has
O(1) push and pop and never needs resizing.

**Pseudocode** (stack, then the engine's `undo()`):
```
push(r): top ← new Node(r, top); size++
pop():   if top = null: return null; r ← top.record; top ← top.next; size--; return r

undo():
  r ← pop()  (none → "Nothing to undo")
  CREATE : unindex(job); table.remove; list remove; graph.removeVertex
  RUN    : unindex(job) (frees the core); r.restore(); index(job)   // back to PENDING/READY, Start −1
  DISABLE: r.restore(); index(job)                               // back into queue/BST/heap/core
  EDIT   : graph.removeEdge(new dep); unindex; r.restore(); graph.addEdge(old dep); index(job)
  DELETE : table.put; list append; graph.addVertex + addEdge(dep); index(job)
  history.append(..., "UNDO", message)
```
**Complexity.** `push`, `pop`, `peek`: O(1). `undo()` as a whole: O(n) because of the
queue and heap removal by id, or O(V² + E) when it removes a graph vertex. Space: O(n).

### 2.5 Doubly linked list: `ExecutionHistoryList`
**File:** `dsa/ExecutionHistoryList.java`
**Rubric topics:** Linked Lists

**Role.** Backs the **History** panel. Every lifecycle event is appended with its hour, job ID,
subject, action and details. Actions: `CREATED`, `RUN`, `STARTED`, `COMPLETED`, `EDITED`,
`DISABLED`, `DELETED`, `UNDO`. The panel reads it oldest-first (`forward()`, from head) or
newest-first (`backward()`, from tail).

**Why this structure.** The log only grows at the end and must be readable in both directions.
Head and tail pointers give O(1) append. The `prev` links let the list be walked backwards
without reversing a copy. The subject is stored inside each entry, so the Activity History view still
shows deleted jobs.

**Pseudocode:**
```
append(hour, id, subject, action, msg):
  e ← new Entry(...); if tail = null: head ← tail ← e
  else: tail.next ← e; e.prev ← tail; tail ← e
forward():  walk e ← head … e.next
backward(): walk e ← tail … e.prev
```
**Complexity.** `append`, `size`, `clear`: O(1). `forward` and `backward`: O(n). Space: O(n).

### 2.6 Binary search tree: `ScheduledTickBST`
**File:** `dsa/ScheduledTickBST.java`
**Rubric topics:** Trees, Searching, Recursion

**Role.** The schedule index. It is keyed by the integer clock hour `scheduledHour` (0–23), and
Manual jobs use the key `-1`. Jobs that share an hour sit in a linked list inside the tree node.
It serves two purposes:
* the start of each `stepHour()`: `search(currentHour)` returns every job scheduled at the hour the
  clock just reached, and the engine marks each of those PENDING jobs as **due**. Manual jobs
  (`-1`) never match.
* **Search by Schedule**: `searchBySchedule(from, to)` uses `rangeQuery`, and `"manual"` maps to `-1`.
* **Execution order prediction**: `getProjectedExecutionOrder` builds a *scratch* BST of the scheduled
  PENDING jobs and reads it in order starting from the current hour, wrapping past midnight.
  See §2.13.

**Why this structure.** Both uses are ordered-key queries: one exact hour, or a range of hours.
A BST finds an exact hour in O(h + k) and a range in O(h + m), with results already sorted.
A hash table cannot answer range queries. A sorted array would make every insert O(n). (The
class name keeps its original "Tick" wording. The key is now a clock hour.)

**Pseudocode:**
```
insert(node, job):                                   // recursive
  if node = null: node ← new TreeNode(job.hour)
  if hour < node.tick: node.left ← insert(node.left, job)
  elif hour > node.tick: node.right ← insert(node.right, job)
  else: append job to node.jobs list; node.count++
rangeQuery(lo, hi): countRange(root) to size the array, then collectRange(root):
  collect(n): if n = null return
              if lo < n.tick: collect(n.left)        // prune subtrees outside [lo, hi]
              if lo ≤ n.tick ≤ hi: output n.jobs
              if hi > n.tick: collect(n.right)
delete(job): find node; unlink the job; if the list is empty, delete the node
             (0 or 1 child: splice it out; 2 children: copy the in-order successor, then delete the successor)
```
**Complexity.** `insert`, `delete`, `search`: O(h + k), where k = jobs at that hour.
`rangeQuery`: O(h + m). `inOrder`: O(n). h is O(log n) on average and O(n) in the worst case
(the tree is unbalanced). Space: O(n).

### 2.7 Directed graph (adjacency list): `EmailDependencyGraph`
**File:** `dsa/EmailDependencyGraph.java`
**Rubric topics:** Graphs, Linked Lists

**Role.** Models **Requires (Jobs that must finish first)**. The manual-run dependency guard
reads the prerequisite id stored on the job and checks that job's status in the hash table, so a
dependent can never bypass its prerequisite. An edge `prereq → dependent` means
the dependent may only run after the prerequisite completes. When a job completes, the engine
calls `dependentsOf(id)` to unlock the jobs that were waiting on it. `deleteJob` uses it to
refuse deleting a job that another job still requires. The UI draws it as the DAG.

**Why this structure.** Dependencies are sparse (each job has at most one prerequisite), so an
adjacency list uses O(V + E) memory, while an adjacency matrix would need O(V²).
`dependentsOf` reads only that vertex's own edge list. Vertices and edges are hand-made linked nodes.

**Pseudocode:**
```
addVertex(id): if find(id) ≠ null: return false; append Vertex to the vertex list
addEdge(a, b): if a or b is missing, or the edge exists: return false; a.edges ← new Edge(b, a.edges)
removeEdge(a, b): unlink b from a's edge list
removeVertex(id): for every other vertex u: removeEdge(u, id); unlink the vertex
dependentsOf(id): ids along find(id).edges
```
**Complexity.** `addVertex`: O(V). `addEdge` and `removeEdge`: O(V + out-degree), because of
the vertex lookup. `removeVertex`: O(V² + E). `dependentsOf`: O(V + out-degree). `edges` and
`vertexIds`: O(V + E). Space: O(V + E).

### 2.8 Recursive DFS: cycle detection and dependency order, `CycleDetector`
**File:** `dsa/CycleDetector.java`
**Rubric topics:** BFS / DFS, Recursion, Graphs

**Role.** Before any dependency edge is stored, on **Add** (`createJob`) and on **Edit**
(`editJob`), the engine calls `linkPrerequisite`, which calls `wouldCreateCycle(graph, dependsOn, id)`.
If the answer is yes, the request is rejected with a clear message and the graph is left unchanged:
* *"A job cannot require itself (EM-101 → EM-101 would create a cycle)"*
* *"Circular dependency blocked: EM-103 already requires EM-101 (directly or indirectly), so EM-101 → EM-103 would create a cycle"*

`dependencyOrder` gives the order the UI shows under the DAG (prerequisites before dependents).

**Why this algorithm.** DFS with three colours finds a back edge, and therefore a cycle, in
O(V + E). One traversal answers the question for the whole graph, with no extra data structures
beyond a colour field on each vertex. Reversed DFS post-order also lists the jobs
prerequisites-first in the same O(V + E). DFS is used rather than BFS because a back edge to a
vertex still on the recursion stack is exactly the definition of a cycle.

**Pseudocode:**
```
wouldCreateCycle(g, from, to):
  added ← g.addEdge(from, to)        // tentatively add
  cycle ← hasCycle(g)
  if added: g.removeEdge(from, to)   // always roll back
  return cycle
hasCycle(g): colour every vertex WHITE; for v WHITE: if dfs(v): return true
dfs(v):
  v.color ← GRAY                     // on the recursion stack
  for each edge v → u:
    if u.color = GRAY: return true   // back edge ⇒ cycle
    if u.color = WHITE and dfs(u): return true
  v.color ← BLACK; return false
dependencyOrder(g): DFS; write each vertex into out[] from the back when it turns BLACK
```
**Complexity.** `hasCycle`, `wouldCreateCycle`, `dependencyOrder`: O(V + E) time. Space: O(V)
for the colours and the recursion depth.

### 2.9 Merge sort (stable): `EmailMergeSorter`
**File:** `dsa/EmailMergeSorter.java`
**Rubric topics:** Sorting, Recursion

**Role.** The Scheduler view's **Sort by** control. **Execution Order (Next Up)** is the default and
uses key `"order"`, which sorts by the predictor's `executionOrder` rank (see §2.13). The other
choices are Job ID, Priority (High to Low) and Schedule Hour. `SchedulerViewPanel` runs it after the search and before Filter by Status.
It always sorts a copy, so the engine's job list and the heap are never reordered.

**Why this algorithm.** Merge sort is O(n log n) in every case and **stable**: jobs with equal
keys keep their creation order, which is what a user expects to see. An unstable sort could swap
equal keys between refreshes, and a quadratic sort would be O(n²) on the whole table.

**Pseudocode:**
```
mergeSort(a, lo, hi):
  if lo ≥ hi: return
  mid ← (lo + hi) / 2; mergeSort(a, lo, mid); mergeSort(a, mid+1, hi); merge(a, lo, mid, hi)
merge: copy a[lo..hi] to buf; take from the right half only if strictly smaller   // stability
```
**Complexity.** O(n log n) time in the best, average and worst case. O(n) extra space for the
buffer, plus O(log n) recursion.

### 2.10 Dynamic programming, 0/1 knapsack: `EmailQuotaOptimizer`
**File:** `dsa/EmailQuotaOptimizer.java`
**Rubric topics:** Dynamic Programming

**Role.** The **Knapsack Quota Optimizer** panel. Given an hour budget W, it chooses the set of
not-yet-started jobs (PENDING or READY) with the largest total **priority** (value) whose total
**duration** (weight) fits in W.

**Why this algorithm.** Trying every subset takes O(2ⁿ). A greedy choice by priority/duration
ratio is not optimal for 0/1 choices. The DP table finds the exact optimum in pseudo-polynomial
O(n·W), and backtracking through the table recovers which jobs were chosen.

**Pseudocode:**
```
dp[0][w] = 0
for i in 1..n: wt ← duration_i, val ← priority_i
  for w in 0..W:
    dp[i][w] ← dp[i-1][w]
    if wt ≤ w: dp[i][w] ← max(dp[i][w], dp[i-1][w-wt] + val)
backtrack: w ← W; for i = n..1: if dp[i][w] ≠ dp[i-1][w]: take job i; w -= wt_i
```
**Complexity.** O(n·W) time and space. The table returned to the UI is capped at 30 × 101 cells.

### 2.11 Fixed-size array timeline: `GanttTimelineArray`
**File:** `dsa/GanttTimelineArray.java`
**Rubric topics:** Arrays

**Role.** The **Gantt chart**. `slots[t]` is the job that ran during the t-th simulated hour
since reset (`elapsedHours`), or IDLE. The UI labels the axis with clock hours
`(START_HOUR + t) mod 24`. Its capacity of 500 is also the session limit
(`EmailSchedulerEngine.MAX_HOURS`, about 20 days). `segments()` compresses runs of consecutive
identical slots into bars.

**Why this structure.** Hours are dense integers starting at 0, so direct array indexing gives
O(1) recording with no hashing or search. Merging equal neighbouring slots into bars for
drawing is one linear pass.

**Pseudocode:**
```
record(t, id): slots[t] ← id
segments(upTo): start ← 0
  for t in 1..upTo: if t = upTo or slots[t] ≠ slots[t-1]: emit (slots[start], start, t); start ← t
```
**Complexity.** `record` and `get`: O(1). `segments`: O(T). Space: O(MAX_TICKS) = O(500).

### 2.12 Linear search / predicate filtering: Filter by Status, `EmailSchedulerEngine.filterByStatus`
**File:** `engine/EmailSchedulerEngine.java` (static method `filterByStatus(EmailJob[] jobs, String status)`)
**Rubric topics:** Searching (linear search)

**Role.** The **Filter by Status** dropdown (All, PENDING, READY, RUNNING, COMPLETED, CANCELLED)
in the Job Dashboard. `SchedulerViewPanel` composes three steps, each on a copy of the list:
1. **search**: Search by ID (hash), Schedule (BST) and Name (linear); every filled box must match, or else all jobs;
2. **sort**: merge sort;
3. **filter**: `filterByStatus`.

That is why the filter combines cleanly with any search. With "All", the list is returned
unchanged. The live count beside each option comes from the `SimulationMetrics` status counts.

**Why this algorithm.** Status is not a key in any of our indexes. The hash table is keyed by
id, the BST by hour, and the heap only holds READY jobs. Building and maintaining a separate
status index would cost memory and add a synchronisation point on every status change. One
linear pass with a predicate is O(n), which is optimal, because every job must be examined at
least once. It reads the list without mutating `EmailJobHashTable`, `EmailPriorityHeap` or
`ScheduledTickBST`.

**Pseudocode:**
```
filterByStatus(jobs, status):
  if status is blank or "ALL": return jobs
  want ← JobStatus.valueOf(status)            // unknown value → IllegalArgumentException
  k ← 0; for j in jobs: if j.status = want: k++        // pass 1: count matches
  out ← new EmailJob[k]; k ← 0
  for j in jobs: if j.status = want: out[k++] ← j      // pass 2: copy matches, order kept
  return out
```
**Complexity.** O(n) time. O(k) extra space for the k matches. It is stable, so the
search and sort order is preserved.

### 2.13 Execution Sequence Predictor ("Sort by Order"), `EmailSchedulerEngine.getProjectedExecutionOrder`
**File:** `engine/EmailSchedulerEngine.java` (`getProjectedExecutionOrder()` and the private helper `insertionSort`)
**Rubric topics:** Heaps, Trees, Sorting (supporting the Order column)

**Role.** Tells the user exactly what is running **now** and what runs **next**. Every job gets
an `executionOrder` rank (1 = first) and an `orderLabel`, read directly by the Swing views:
* the **Order** column pills: ▶ NOW, NEXT, #2, #3, …, then muted labels such as "Sched Hr 10",
  "After EM-101", "Manual" and "—";
* the navbar readout **Status: RUNNING (EM-xxx)** and **Up Next: EM-xxx** (the job labelled NEXT);
* the default **Sort by → Execution Order (Next Up)**, which is `EmailMergeSorter` with key `"order"`.

It is recomputed on every UI refresh, so it updates automatically after an hour step, a new
job, an edit, Disable, Delete, Undo or a manual bypass Run. The prediction is read-only: the
live heap, BST and queue are never modified.

**Why these algorithms.** Each group of jobs is ordered by the structure that already decides
when those jobs will run:

| Group (in rank order) | Ordered by | Label |
|---|---|---|
| 1. RUNNING job | the single core | `NOW` |
| 2. READY jobs | `EmailPriorityHeap.projectedOrder()`: non-destructive copy extraction, exactly the dispatch order | `NEXT`, `#2`, `#3`, … (`No address` if the recipient is empty, because that job will Send Fail at dispatch, not be sent) |
| 3. PENDING, Automatic, prerequisite done | scratch `ScheduledTickBST`, read in order with `rangeQuery(now, 23)` then `rangeQuery(0, now−1)`, so the soonest hour comes first even across midnight; ties broken by priority DESC | `Sched Hr 10`, `Sched Hr 7 (tmrw)`, `Due now` |
| 4. PENDING, waiting on a prerequisite | walk up the single-parent chain (`EmailDependencyGraph` edges, looked up through the hash table) and count unfinished ancestors; fewest first, then priority DESC | `After EM-101`, or `Blocked: EM-102 cancelled` |
| 5. PENDING, Manual | priority DESC | `Manual` |
| 6. COMPLETED / CANCELLED | creation order | `—` |

Ties in groups 3–5 are broken with a hand-written **stable insertion sort** (key ASC, then
priority DESC). In group 3 the BST walk has already put the jobs in hour order, so the insertion
sort only reorders jobs that share an hour. Insertion sort is *adaptive*: on input that is
already almost sorted it runs in O(n), which is why it suits this step better than a second
O(n log n) sort.

**Pseudocode:**
```
getProjectedExecutionOrder():
  out ← []
  if running: label NOW; append
  pos ← 0
  for j in readyHeap.projectedOrder():                 // copy-extraction, O(n log n)
    label ← no recipient ? "No address" : (pos++ = 0 ? "NEXT" : "#" + pos); append
  scratch ← new ScheduledTickBST
  for j PENDING, Automatic, prerequisite done: scratch.insert(j)
  for j in scratch.rangeQuery(currentHour, 23) ++ scratch.rangeQuery(0, currentHour − 1):
    key ← due ? −1 : (hour − currentHour + 24) mod 24; label "Sched Hr h" (+ " (tmrw)"); append
  insertionSort(group, key ASC, priority DESC)
  for j PENDING, Automatic, prerequisite not done:
    key ← number of non-COMPLETED ancestors (chain walk); label "After <prereq>"; append
  insertionSort(group)
  for j PENDING Manual: key ← 0; label "Manual"; append; insertionSort(group)
  for j COMPLETED / CANCELLED: label "—"; append
  for i: out[i].executionOrder ← i + 1
```
**Complexity.** O(n log n) heap projection + O(n·h) scratch BST build + O(n·depth) chain walks +
O(n + t) insertion sorts (t = out-of-order pairs, usually tiny). Overall **O(n log n + n·h)**
time and O(n) extra space. `isFinished` and the live structures are unaffected.

### 2.14 Supporting algorithms outside `dsa/`
* **Prerequisite-chain walk**, `EmailSchedulerEngine.waitsOnManualRun`. Each job has at most one
  parent, so the ancestors of a job form a single chain. `isFinished()` follows `dependsOn` links
  upward in O(depth) per job. The walk always ends because `CycleDetector` keeps the graph acyclic.
* **Whole-hour clock arithmetic**, `EmailSchedulerEngine.stepHour()` and `now()`. The clock wraps
  with `currentHour = (currentHour + 1) mod 24` and advances `dayCount` at midnight. Absolute
  time is `(dayCount − 1)·24 + currentHour`, so every update is O(1).
* **Email address check** (input validation, not a rubric DSA topic), `EmailJob.isValidEmail` with
  `java.util.regex.Pattern` `^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$` (johndoe@example.com shape).
  `createJob` / `editJob` refuse a non-empty address that does not match, with
  `EmailSchedulerEngine.INVALID_EMAIL`. An empty address is accepted and **Send Fails** when the job is
  dispatched or Run: it becomes CANCELLED without using the core, and `ExecutionHistoryList` records
  `SEND FAILED` ("Send Failed: No recipient address detected"). The Swing form re-runs the same check on
  every keystroke (red / green / amber hint). O(len) per check.
* **Linear search by name**, `EmailSchedulerEngine.searchByName`. A case-insensitive substring match
  on subject or recipient, O(n·L) where L is the text length. A substring match cannot use the
  hash table or the BST, so a scan is the honest choice here.

### 2.15 Greedy dispatch: `EmailSchedulerEngine.stepHour` with `EmailPriorityHeap`
**File:** `engine/EmailSchedulerEngine.java` (step (c), "GREEDY dispatch")
**Rubric topics:** Greedy Algorithms, Heaps

**Role.** Whenever the single core is idle, the dispatcher makes the locally best choice: it takes
the highest-priority READY job (`readyHeap.extractMax()`) and runs it to completion. It never
looks ahead and never revisits a choice (non-preemptive). This is the job the navbar shows as
RUNNING and the Order column marks `NOW`.

**Why this algorithm.** "Highest priority first" *is* the scheduling policy, so a greedy rule
expresses it directly, and the heap makes each choice O(log n). The Knapsack Quota Optimizer
(2.10) shows where greedy is not enough: for a fixed hour budget, the best subset needs dynamic
programming.

**Pseudocode:**
```
while running = null and readyHeap not empty:
  next ← readyHeap.extractMax()          // greedy choice
  if next has no recipient: cancel(next) as SEND FAILED; continue
  running ← next; set Start once
```
**Complexity.** O(log n) per dispatch.

---

## 3. Summary Big-O table (for the defense)

| # | Structure / algorithm | Class | Key operations | Time | Space |
|---|---|---|---|---|---|
| 1 | Hash table (chaining, load ≤ 0.75) | `EmailJobHashTable` | put / get / remove | O(1) avg, O(n) worst; rehash O(n) | O(n + cap) |
| 2 | Binary max-heap | `EmailPriorityHeap` | insert / extractMax / peek / removeById / projectedOrder | O(log n) / O(log n) / O(1) / O(n) / O(n log n) | O(n) |
| 3 | Circular-array queue | `IncomingEmailQueue` | enqueue / dequeue / removeById | O(1) amortized / O(1) / O(n) | O(n) |
| 4 | Linked stack | `UndoActionStack` | push / pop / peek | O(1) | O(n) |
| 5 | Doubly linked list | `ExecutionHistoryList` | append / forward / backward | O(1) / O(n) / O(n) | O(n) |
| 6 | Binary search tree | `ScheduledTickBST` | insert / delete / search / rangeQuery | O(h + k) / O(h + k) / O(h + k) / O(h + m) | O(n) |
| 7 | Adjacency-list digraph | `EmailDependencyGraph` | addVertex / addEdge / dependentsOf / removeVertex | O(V) / O(V + deg) / O(V + deg) / O(V² + E) | O(V + E) |
| 8 | DFS (3-colour), dependency order | `CycleDetector` | wouldCreateCycle / dependencyOrder | O(V + E) | O(V) |
| 9 | Merge sort (stable) | `EmailMergeSorter` | sort | O(n log n) | O(n) |
| 10 | 0/1 knapsack DP | `EmailQuotaOptimizer` | optimize | O(n·W) | O(n·W) |
| 11 | Fixed timeline array | `GanttTimelineArray` | record / segments | O(1) / O(T) | O(500) |
| 12 | Linear search / predicate filter | `EmailSchedulerEngine.filterByStatus` | Filter by Status | O(n) | O(k) |
| 13 | Execution order predictor (heap copy-extraction + BST in-order + insertion sort) | `EmailSchedulerEngine.getProjectedExecutionOrder` | Sort by Order / Up Next | O(n log n + n·h) | O(n) |
| 14 | Greedy dispatch | `EmailSchedulerEngine.stepHour` | extractMax per idle hour | O(log n) | O(1) |

**Engine operations** (`EmailSchedulerEngine`):

| Operation | Dominant cost |
|---|---|
| `createJob` (Add) | O(V + E), from the DFS cycle check |
| `editJob` (Edit) | O(V + E) DFS + O(n) unindex + O(h) BST re-key |
| `manualBypassRun` (Run, bypass) | O(1) avg dependency lookup + O(n) queue/heap removal + O(h) BST delete |
| `disableJob` (Disable) | O(n) removal from queue / heap, plus O(h) from the BST |
| `deleteJob` (Delete) | O(V² + E), from graph vertex removal |
| `undo` | O(1) pop + the cost of reversing that action |
| `step` (1 hour) | O(q·h) drain + O(h + k) BST hour lookup + O(n) due-job pass with O(log n) per promotion + O(log n) dispatch |
| `isFinished` / `run` | O(n·depth) per check; `run` repeats `step` until finished |
| `searchById` / `searchBySchedule` / `searchByName` | O(1) avg / O(h + m + q) / O(n·L) |
| `sortJobs` / `filterByStatus` | O(n log n) / O(n) |
| `getProjectedExecutionOrder` (every UI refresh) | O(n log n + n·h) |
| `optimize` | O(n·W) |

---

## 4. Design question: one dependency vs. two

### 4.1 Why the "Requires" dropdown allows only ONE dependency

**UI simplicity.** A single `<select>` labelled *Requires (Jobs that must finish first)* has one
obvious default (**None**). It cannot hold a duplicate choice, and the user only has to read one
value. The Edit dialog reuses the same dropdown. The job's own ID is left out of the list, and
cancelled jobs are left out too.

**DAG benefits.**
1. **One prerequisite edge per job.** Every vertex has in-degree 0 or 1, so the graph is a
   *forest*: each job has at most one parent. `EmailJob.dependsOn` is a single `String`, and
   `UndoRecord` saves one value.
2. **Straightforward DFS cycle detection.** `CycleDetector.wouldCreateCycle` tests one tentative
   edge in O(V + E). On **Add**, the new vertex has no outgoing edges yet, so the only possible
   cycle is a self-reference, which is reported as "A job cannot require itself". On **Edit**,
   real cycles are possible. For example, with EM-101 → EM-102 → EM-103, making EM-101 require
   EM-103 is blocked.
3. **Direct readiness unlocking.** A job is ready once its one parent is `COMPLETED`, which is a
   single O(1) status check (`prerequisiteDone`). When a job finishes, `stepHour()` loops over
   `graph.dependentsOf(id)` and promotes each due PENDING child straight to READY. No counters
   need maintaining. `isFinished()` only walks a single chain upward (`waitsOnManualRun`), and
   `deleteJob` only has to ask "does anyone depend on me?".

### 4.2 What changes with TWO dependencies

**UI/UX**
* Use two dropdowns (*Requires #1*, *Requires #2*, both defaulting to **None**) or a small
  multi-select / checkbox list limited to two choices.
* **Prevent self-selection.** Leave the job's own ID out of both lists, as `fillRequires` already does.
* **Prevent duplicate picks.** Remove the value chosen in #1 from #2's options. The engine must
  still reject `dependsOn[0] = dependsOn[1]`, since the client cannot be trusted.
* The Dependency column shows `EM-101, EM-104`, and the DAG view can now show diamonds
  (two parents merging into one child).

**DSA / backend logic**
* **Model:** `dependsOn` becomes `String[]` (length ≤ 2). The `UndoRecord` snapshot saves the
  array, and `JobFormPanel` shows two Requires dropdowns.
* **In-degree counter:** each job keeps `inDegree`, the number of prerequisites not yet
  `COMPLETED`. It is set on create or edit, and decremented for every child in
  `graph.dependentsOf(id)` when a parent completes:
  ```
  onComplete(parent):
    for child in graph.dependentsOf(parent.id):
      child.inDegree--
      if child.inDegree = 0 and child is PENDING and due: child.status ← READY; readyHeap.insert(child)
  ```
  The child stays **PENDING until `inDegree == 0`**, which means **both** parents have reached
  COMPLETED.
* **Multi-branch DFS cycle validation:** add *both* tentative edges, run `hasCycle` once (O(V + E)),
  then roll both back. Either edge alone, or the two together, can close a cycle through
  different branches.
* **Knock-on changes:**
  * `waitsOnManualRun` becomes a DFS over all ancestors with a visited mark, because diamonds
    mean shared ancestors.
  * Cancellation rule: if **any** parent is CANCELLED, the child is cancelled.
  * The manual-run dependency guard in `manualBypassRun` must check that **every** parent is COMPLETED.
  * Undo of an edit must restore two edges and recompute `inDegree`.
* **Complexity:** cycle checking stays O(V + E). The readiness check goes from O(1) to O(k) for
  k parents, but the `inDegree` counter turns it back into O(1) per completion event. Memory
  grows to O(V + E) with E ≤ 2V.

**Bottom line:** one dependency keeps the UI to a single choice, keeps the graph a forest and
needs no counters. Two dependencies make the graph a general DAG, with in-degree tracking,
duplicate prevention and multi-edge DFS validation. That is more power, but every layer gets
more complex.
