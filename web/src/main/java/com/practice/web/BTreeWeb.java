package com.practice.web;

import com.practice.BTree;
import org.teavm.jso.JSExport;

/**
 * The JavaScript API of the visualizer. TeaVM compiles this class (and the B-tree it uses)
 * into an ES module; each {@link JSExport} method becomes a function the UI can import.
 * <p>
 * Every operation returns JSON: the steps the algorithm took, each with a snapshot of the
 * tree right after that step, followed by the final tree.
 */
public final class BTreeWeb {
    private static BTree tree = new BTree(BTree.DEFAULT_DEGREE);

    private BTreeWeb() {
    }

    /** Starts over with an empty tree of minimum degree {@code t}. */
    @JSExport
    public static String reset(int t) {
        tree = new BTree(t);
        return record(() -> {
        });
    }

    @JSExport
    public static String insert(int key) {
        return record(() -> tree.add(key));
    }

    @JSExport
    public static String remove(int key) {
        return record(() -> tree.remove(key));
    }

    @JSExport
    public static String search(int key) {
        return record(() -> tree.contains(key));
    }

    /** Inserts several keys at once without recording steps. */
    @JSExport
    public static String insertAll(int[] keys) {
        for (int key : keys) {
            tree.add(key);
        }
        return record(() -> {
        });
    }

    @JSExport
    public static String state() {
        return record(() -> {
        });
    }

    private static String record(Runnable operation) {
        StepRecorder recorder = new StepRecorder(tree);
        tree.setListener(recorder);
        try {
            operation.run();
        } finally {
            tree.setListener(null);
        }
        return recorder.toJson();
    }
}
