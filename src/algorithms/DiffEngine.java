package algorithms;

import datastructures.MyArrayList;

public class DiffEngine {
    public String diff(String oldContent, String newContent) {
        String[] oldLines = splitLines(oldContent);
        String[] newLines = splitLines(newContent);

        int n = oldLines.length;
        int m = newLines.length;

        int[][] dp = new int[n + 1][m + 1];

        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                if (oldLines[i - 1].equals(newLines[j - 1])) {
                    dp[i][j] = dp[i - 1][j - 1] + 1;

                } else {
                    dp[i][j] = Math.max(
                            dp[i - 1][j],
                            dp[i][j - 1]
                    );
                }
            }
        }

        MyArrayList<String> changes = new MyArrayList<>();
        int i = n;
        int j = m;

        while (i > 0 || j > 0) {

            if (i > 0 && j > 0 && oldLines[i - 1].equals(newLines[j - 1])) {
                changes.add(" " + oldLines[i - 1]);
                i--;
                j--;

            } else if (j > 0 && (i == 0 || dp[i][j - 1] >= dp[i - 1][j])) {
                changes.add("+" + newLines[j - 1]);
                j--;

            } else {
                changes.add("-" + oldLines[i - 1]);
                i--;
            }
        }

        StringBuilder result = new StringBuilder();

        for (int k = changes.size() - 1; k >= 0; k--) {
            result.append(changes.get(k));

            if (k > 0) {
                result.append("\n");
            }
        }

        return result.toString();
    }

    private String[] splitLines(String content) {
        if (content.isEmpty()) return new String[0];

        String[] lines = content.split("\\R", -1);

        if (content.endsWith("\n") || content.endsWith("\r")) {
            String[] result = new String[lines.length - 1];

            System.arraycopy(lines, 0, result, 0, result.length);

            return result;
        }

        return lines;
    }
}
