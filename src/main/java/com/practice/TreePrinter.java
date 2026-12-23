package com.practice;

import java.util.Arrays;

/**
 * Draws a B-tree top-down, every parent centered over its children:
 * <pre>
 *             [20, 100]
 *      +----------+---------+
 * [1, 13, 15]   [31]   [200, 501]
 * </pre>
 * (The real output uses box-drawing characters for the connector lines.)
 */
final class TreePrinter {
    private static final int GAP = 3;

    private static final char LINE = '\u2500';
    private static final char CORNER_LEFT = '\u250C';
    private static final char CORNER_RIGHT = '\u2510';
    private static final char TEE_DOWN = '\u252C';
    private static final char TEE_UP = '\u2534';
    private static final char CROSS = '\u253C';
    private static final char TEE_RIGHT = '\u251C';
    private static final char TEE_LEFT = '\u2524';

    private TreePrinter() {
    }

    static String print(BTree.Node root) {
        int width = width(root);
        char[][] grid = new char[height(root) * 2 - 1][width];
        for (char[] row : grid) {
            Arrays.fill(row, ' ');
        }

        draw(root, 0, 0, width, grid);

        StringBuilder sb = new StringBuilder();
        for (char[] row : grid) {
            sb.append(new String(row).stripTrailing()).append('\n');
        }
        return sb.toString();
    }

    private static int height(BTree.Node root) {
        int height = 1;
        for (BTree.Node node = root; !node.leaf; node = node.children[0]) {
            height++;
        }
        return height;
    }

    private static int width(BTree.Node node) {
        int labelWidth = node.label().length();
        return node.leaf ? labelWidth : Math.max(labelWidth, childrenWidth(node));
    }

    private static int childrenWidth(BTree.Node node) {
        int total = GAP * node.size;
        for (int i = 0; i <= node.size; i++) {
            total += width(node.children[i]);
        }
        return total;
    }

    /** Draws the subtree of {@code node} inside columns {@code [left, left + width)}; returns the label's center column. */
    private static int draw(BTree.Node node, int depth, int left, int width, char[][] grid) {
        String label = node.label();
        if (node.leaf) {
            return writeLabel(label, left + (width - label.length()) / 2, grid[depth * 2]);
        }

        int x = left + (width - childrenWidth(node)) / 2;
        int[] childCenters = new int[node.size + 1];
        for (int i = 0; i <= node.size; i++) {
            int childWidth = width(node.children[i]);
            childCenters[i] = draw(node.children[i], depth + 1, x, childWidth, grid);
            x += childWidth + GAP;
        }

        int center = writeLabel(label, labelStart(label, childCenters, left, width), grid[depth * 2]);
        drawConnectors(grid[depth * 2 + 1], center, childCenters);
        return center;
    }

    /** Centers the label over its children, snapping onto a child that is one column off. */
    private static int labelStart(String label, int[] childCenters, int left, int width) {
        int first = childCenters[0];
        int last = childCenters[childCenters.length - 1];
        int target = (first + last) / 2;
        for (int c : childCenters) {
            if (Math.abs(c - target) <= 1) {
                target = c;
            }
        }
        int start = target - label.length() / 2;
        return Math.max(left, Math.min(start, left + width - label.length()));
    }

    private static void drawConnectors(char[] line, int parentCenter, int[] childCenters) {
        int first = childCenters[0];
        int last = childCenters[childCenters.length - 1];

        Arrays.fill(line, first, last + 1, LINE);
        for (int i = 1; i < childCenters.length - 1; i++) {
            line[childCenters[i]] = TEE_DOWN;
        }
        line[first] = CORNER_LEFT;
        line[last] = CORNER_RIGHT;

        if (parentCenter == first) {
            line[parentCenter] = TEE_RIGHT;
        } else if (parentCenter == last) {
            line[parentCenter] = TEE_LEFT;
        } else if (line[parentCenter] == TEE_DOWN) {
            line[parentCenter] = CROSS;
        } else {
            line[parentCenter] = TEE_UP;
        }
    }

    private static int writeLabel(String label, int start, char[] row) {
        label.getChars(0, label.length(), row, start);
        return start + label.length() / 2;
    }
}
