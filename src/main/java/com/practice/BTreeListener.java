package com.practice;

/**
 * Receives every step of an insert, delete or search, right after the tree changed.
 * The tree is in a consistent, drawable state whenever a step is reported.
 */
@FunctionalInterface
public interface BTreeListener {
    BTreeListener NONE = (type, key, nodeIds) -> {
    };

    /**
     * @param type    what happened
     * @param key     the key the step is about (the inserted, removed, moved or median key)
     * @param nodeIds ids of the nodes involved, in the order documented on {@link StepType}
     */
    void onStep(StepType type, int key, int... nodeIds);
}
