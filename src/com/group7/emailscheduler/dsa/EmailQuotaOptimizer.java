package com.group7.emailscheduler.dsa;

import com.group7.emailscheduler.model.EmailJob;

/**
 * Rubric topic: <b>Dynamic Programming</b> (0/1 knapsack table).
 * <p>Role: the Knapsack Quota Optimizer. Given an hour budget W, choose the subset of not-yet-started
 * jobs with the highest total priority (value) whose total duration (weight) fits W.
 * dp[i][w] = best value using the first i jobs with capacity w; the chosen jobs are recovered by walking
 * the table backwards. Exact, unlike a greedy pick, and far cheaper than trying all 2^n subsets.
 * <p>Big-O: O(n * W) time and space.
 */
public final class EmailQuotaOptimizer {
    /** Maximum rows (including the empty-set row 0) of the DP table returned for display. */
    public static final int MAX_TABLE_ROWS = 30;
    /** Maximum columns (capacities 0..100) of the DP table returned for display. */
    public static final int MAX_TABLE_COLS = 101;

    /**
     * Optimisation result.
     * @param selected    chosen jobs, in input order
     * @param totalValue  sum of selected priorities
     * @param totalWeight sum of selected durations (hours)
     * @param table       DP table truncated to at most MAX_TABLE_ROWS x MAX_TABLE_COLS
     * @param tableRows   row labels: "-" for row 0, then the job id of each row
     */
    public record Result(EmailJob[] selected, int totalValue, int totalWeight, int[][] table, String[] tableRows) { }

    private EmailQuotaOptimizer() { }

    /**
     * Solves the knapsack. O(n * W) time and space.
     * @throws IllegalArgumentException if budget is negative
     */
    public static Result optimize(EmailJob[] jobs, int budget) {
        if (budget < 0) throw new IllegalArgumentException("budget must be >= 0");
        int n = jobs.length;
        int[][] dp = new int[n + 1][budget + 1];
        for (int i = 1; i <= n; i++) {
            int wt = jobs[i - 1].getDuration(), val = jobs[i - 1].getPriority();
            for (int w = 0; w <= budget; w++) {
                dp[i][w] = dp[i - 1][w];
                if (wt <= w && dp[i - 1][w - wt] + val > dp[i][w]) dp[i][w] = dp[i - 1][w - wt] + val;
            }
        }

        // backtrack: job i was taken iff it changed the optimum
        boolean[] take = new boolean[n];
        int count = 0, w = budget, weight = 0;
        for (int i = n; i >= 1; i--) {
            if (dp[i][w] != dp[i - 1][w]) {
                take[i - 1] = true;
                count++;
                w -= jobs[i - 1].getDuration();
                weight += jobs[i - 1].getDuration();
            }
        }
        EmailJob[] selected = new EmailJob[count];
        int k = 0;
        for (int i = 0; i < n; i++) if (take[i]) selected[k++] = jobs[i];

        int rows = Math.min(n + 1, MAX_TABLE_ROWS), cols = Math.min(budget + 1, MAX_TABLE_COLS);
        int[][] table = new int[rows][cols];
        String[] labels = new String[rows];
        for (int i = 0; i < rows; i++) {
            System.arraycopy(dp[i], 0, table[i], 0, cols);
            labels[i] = i == 0 ? "-" : jobs[i - 1].getId();
        }
        return new Result(selected, dp[n][budget], weight, table, labels);
    }
}
