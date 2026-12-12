package com.group7.emailscheduler.dsa;

/**
 * Rubric topics: <b>BFS / DFS</b>, <b>Recursion</b> (on <b>Graphs</b>).
 * <p>Role: before a "Requires" dependency is saved (Add or Edit), a recursive depth-first search
 * checks that the new edge cannot close a loop, because a cycle would block its jobs forever. A second
 * DFS (reversed post-order) lists jobs prerequisites-first for the Live DSA &amp; Tools page.
 * <p>Colouring: WHITE (unvisited) / GRAY (on the recursion stack) / BLACK (finished); reaching a
 * GRAY vertex is a back edge, which means a cycle.
 * <p>Big-O: O(V + E) time per search, O(V) space for the recursion stack.
 */
public final class CycleDetector {
    private static final int WHITE = 0, GRAY = 1, BLACK = 2;

    private CycleDetector() { }

    /** @return true if the graph contains a directed cycle. O(V + E). */
    public static boolean hasCycle(EmailDependencyGraph g) {
        resetColors(g);
        for (EmailDependencyGraph.Vertex v = g.head(); v != null; v = v.next) {
            if (v.color == WHITE && dfsFindsBackEdge(v)) return true;
        }
        return false;
    }

    /**
     * Tests whether adding from -> to would create a cycle by adding the edge temporarily,
     * running the coloured DFS and then removing it again. The graph is left unchanged.
     * O(V + E).
     */
    public static boolean wouldCreateCycle(EmailDependencyGraph g, String from, String to) {
        boolean added = g.addEdge(from, to);
        boolean cycle = hasCycle(g);
        if (added) g.removeEdge(from, to);
        return cycle;
    }

    private static boolean dfsFindsBackEdge(EmailDependencyGraph.Vertex v) {
        v.color = GRAY;
        for (EmailDependencyGraph.Edge e = v.edges; e != null; e = e.next) {
            if (e.to.color == GRAY) return true;
            if (e.to.color == WHITE && dfsFindsBackEdge(e.to)) return true;
        }
        v.color = BLACK;
        return false;
    }

    /**
     * DFS dependency order: prerequisites before dependents, read from the reversed DFS post-order
     * (a job is written only after every job it unlocks). Assumes the graph is acyclic (the engine
     * guarantees this). O(V + E).
     */
    public static String[] dependencyOrder(EmailDependencyGraph g) {
        resetColors(g);
        String[] out = new String[g.vertexCount()];
        int[] next = { out.length - 1 };
        for (EmailDependencyGraph.Vertex v = g.head(); v != null; v = v.next) {
            if (v.color == WHITE) orderVisit(v, out, next);
        }
        return out;
    }

    private static void orderVisit(EmailDependencyGraph.Vertex v, String[] out, int[] next) {
        v.color = GRAY;
        for (EmailDependencyGraph.Edge e = v.edges; e != null; e = e.next) {
            if (e.to.color == WHITE) orderVisit(e.to, out, next);
        }
        v.color = BLACK;
        out[next[0]--] = v.id;
    }

    private static void resetColors(EmailDependencyGraph g) {
        for (EmailDependencyGraph.Vertex v = g.head(); v != null; v = v.next) v.color = WHITE;
    }
}
