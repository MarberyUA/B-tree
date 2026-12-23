package com.practice.web;

import com.practice.BTree;
import com.practice.BTreeListener;
import com.practice.NodeView;
import com.practice.StepType;

import java.util.HashMap;
import java.util.Map;

/**
 * Records every step of one operation as JSON:
 * <pre>
 * { "t": 2, "size": 8, "height": 2,
 *   "steps": [ { "type": "SPLIT", "key": 30, "nodes": [3, 7, 1],
 *                "message": "...", "tree": {...} }, ... ],
 *   "tree": { "id": 1, "keys": [20, 100], "children": [ ... ] } }
 * </pre>
 */
final class StepRecorder implements BTreeListener {
    private final BTree tree;
    private final StringBuilder steps = new StringBuilder();
    private int stepCount;

    StepRecorder(BTree tree) {
        this.tree = tree;
    }

    @Override
    public void onStep(StepType type, int key, int... nodeIds) {
        Map<Integer, String> labels = new HashMap<>();
        String snapshot = snapshot(tree.root(), labels);

        if (stepCount++ > 0) {
            steps.append(',');
        }
        steps.append("{\"type\":\"").append(type.name())
                .append("\",\"key\":").append(key)
                .append(",\"nodes\":").append(intArray(nodeIds))
                .append(",\"message\":\"").append(escape(message(type, key, nodeIds, labels)))
                .append("\",\"tree\":").append(snapshot)
                .append('}');
    }

    String toJson() {
        return "{\"t\":" + tree.degree()
                + ",\"size\":" + tree.size()
                + ",\"height\":" + tree.height()
                + ",\"steps\":[" + steps + "]"
                + ",\"tree\":" + snapshot(tree.root(), new HashMap<>())
                + '}';
    }

    private static String message(StepType type, int key, int[] nodes, Map<Integer, String> labels) {
        String first = nodes.length > 0 ? labels.getOrDefault(nodes[0], "[]") : "";
        String second = nodes.length > 1 ? labels.getOrDefault(nodes[1], "[]") : "";
        String third = nodes.length > 2 ? labels.getOrDefault(nodes[2], "[]") : "";

        switch (type) {
            case VISIT:
                return "Visit " + first;
            case FOUND:
                return "Found " + key + " in " + first;
            case NOT_FOUND:
                return key + " is not in the tree";
            case DUPLICATE:
                return key + " is already in the tree, nothing to do";
            case NEW_ROOT:
                return "The root is full: create a new empty root above it (the tree grows one level)";
            case SPLIT:
                return "Split the full node: median " + key + " moves up into " + third
                        + ", leaving " + first + " and " + second;
            case INSERT:
                return "Insert " + key + " into leaf " + first;
            case REMOVE:
                return "Remove " + key + " from leaf " + first;
            case REPLACE_WITH_PREDECESSOR:
                return "Replace the key with its predecessor " + key
                        + " (the largest key on the left), then delete " + key + " from the left subtree";
            case REPLACE_WITH_SUCCESSOR:
                return "Replace the key with its successor " + key
                        + " (the smallest key on the right), then delete " + key + " from the right subtree";
            case BORROW_FROM_LEFT:
                return "Borrow from the left sibling: " + key + " moves up into " + first
                        + ", the separator moves down into " + second;
            case BORROW_FROM_RIGHT:
                return "Borrow from the right sibling: " + key + " moves up into " + first
                        + ", the separator moves down into " + second;
            case MERGE:
                return "Merge: separator " + key + " moves down and joins two children into " + second;
            case ROOT_COLLAPSE:
                return "The root is empty: its only child becomes the root (the tree shrinks one level)";
            default:
                return type.name();
        }
    }

    /** Serializes the subtree of {@code node}, filling {@code labels} with id -> "[k1, k2]". */
    private static String snapshot(NodeView node, Map<Integer, String> labels) {
        int[] keys = node.keys();
        labels.put(node.id(), label(keys));

        StringBuilder sb = new StringBuilder();
        sb.append("{\"id\":").append(node.id())
                .append(",\"keys\":").append(intArray(keys))
                .append(",\"children\":[");
        int i = 0;
        for (NodeView child : node.children()) {
            if (i++ > 0) {
                sb.append(',');
            }
            sb.append(snapshot(child, labels));
        }
        return sb.append("]}").toString();
    }

    private static String label(int[] keys) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < keys.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(keys[i]);
        }
        return sb.append(']').toString();
    }

    private static String intArray(int[] values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(values[i]);
        }
        return sb.append(']').toString();
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
