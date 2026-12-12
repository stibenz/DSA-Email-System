package com.group7.emailscheduler.dsa;

/**
 * Rubric topic: <b>Graphs</b> (directed adjacency list, built from hand-made <b>Linked Lists</b>).
 * <p>Role: models "Requires (Jobs that must finish first)". An edge prereq -&gt; dependent means the
 * dependent may only run after the prerequisite completes; when a job completes, its out-edges name the
 * jobs to unlock. Vertices are kept in insertion order.
 * <p>Big-O: addVertex O(V), addEdge / dependentsOf O(V + out-degree) (vertex lookup in the list); space O(V + E),
 * far smaller than an O(V^2) adjacency matrix for sparse dependencies.
 */
public class EmailDependencyGraph {

    /** Vertex with its outgoing edge list. The colour field is scratch space for DFS. */
    static final class Vertex {
        final String id;
        Edge edges;
        Vertex next;
        int color;
        Vertex(String id) { this.id = id; }
    }

    /** Outgoing edge pointing directly at the target vertex. */
    static final class Edge {
        final Vertex to;
        Edge next;
        Edge(Vertex to, Edge next) { this.to = to; this.next = next; }
    }

    private Vertex head;
    private Vertex tail;
    private int vertexCount;
    private int edgeCount;

    /** @return the vertex list head (package-private, used by CycleDetector). */
    Vertex head() { return head; }

    /** Finds a vertex by id. O(V). */
    Vertex find(String id) {
        for (Vertex v = head; v != null; v = v.next) if (v.id.equals(id)) return v;
        return null;
    }

    /**
     * Adds a vertex. O(V) (duplicate check).
     * @return false if it already exists
     */
    public boolean addVertex(String id) {
        if (find(id) != null) return false;
        Vertex v = new Vertex(id);
        if (head == null) head = v; else tail.next = v;
        tail = v;
        vertexCount++;
        return true;
    }

    /**
     * Removes a vertex and every edge touching it. O(V^2 + E) (each edge removal does an O(V) vertex lookup).
     * @return false if absent
     */
    public boolean removeVertex(String id) {
        Vertex prev = null, v = head;
        while (v != null && !v.id.equals(id)) { prev = v; v = v.next; }
        if (v == null) return false;
        for (Vertex u = head; u != null; u = u.next) if (u != v) removeEdge(u.id, id);
        for (Edge e = v.edges; e != null; e = e.next) edgeCount--;
        if (prev == null) head = v.next; else prev.next = v.next;
        if (tail == v) tail = prev;
        vertexCount--;
        return true;
    }

    /**
     * Adds edge from -> to. Both vertices must exist. Does NOT check for cycles; callers use
     * {@link CycleDetector#wouldCreateCycle} first. O(V + out-degree).
     * @return false if a vertex is missing or the edge already exists
     */
    public boolean addEdge(String from, String to) {
        Vertex a = find(from), b = find(to);
        if (a == null || b == null || hasEdge(a, b)) return false;
        a.edges = new Edge(b, a.edges);
        edgeCount++;
        return true;
    }

    /**
     * Removes edge from -> to. O(V + out-degree).
     * @return false if absent
     */
    public boolean removeEdge(String from, String to) {
        Vertex a = find(from);
        if (a == null) return false;
        Edge prev = null;
        for (Edge e = a.edges; e != null; prev = e, e = e.next) {
            if (e.to.id.equals(to)) {
                if (prev == null) a.edges = e.next; else prev.next = e.next;
                edgeCount--;
                return true;
            }
        }
        return false;
    }

    private boolean hasEdge(Vertex a, Vertex b) {
        for (Edge e = a.edges; e != null; e = e.next) if (e.to == b) return true;
        return false;
    }

    /** @return ids of jobs that depend directly on {@code id}. O(V + out-degree). */
    public String[] dependentsOf(String id) {
        Vertex v = find(id);
        if (v == null) return new String[0];
        int n = 0;
        for (Edge e = v.edges; e != null; e = e.next) n++;
        String[] out = new String[n];
        int k = 0;
        for (Edge e = v.edges; e != null; e = e.next) out[k++] = e.to.id;
        return out;
    }

    /** @return all vertex ids in insertion order. O(V). */
    public String[] vertexIds() {
        String[] out = new String[vertexCount];
        int k = 0;
        for (Vertex v = head; v != null; v = v.next) out[k++] = v.id;
        return out;
    }

    /** @return all edges as {from, to} pairs. O(V + E). */
    public String[][] edges() {
        String[][] out = new String[edgeCount][];
        int k = 0;
        for (Vertex v = head; v != null; v = v.next) {
            for (Edge e = v.edges; e != null; e = e.next) out[k++] = new String[] { v.id, e.to.id };
        }
        return out;
    }

    /** @return vertex count. O(1). */
    public int vertexCount() { return vertexCount; }

    /** @return edge count. O(1). */
    public int edgeCount() { return edgeCount; }

    /** Removes everything. O(1). */
    public void clear() {
        head = tail = null;
        vertexCount = edgeCount = 0;
    }
}
