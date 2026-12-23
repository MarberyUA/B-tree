package com.practice;

/** The kinds of steps a {@link BTree} reports to a {@link BTreeListener}. */
public enum StepType {
    /** Entered a node on the way down. Nodes: the visited node. */
    VISIT,
    /** The key was found. Nodes: the node holding it. */
    FOUND,
    /** The key is not in the tree. No nodes. */
    NOT_FOUND,
    /** The key is already in the tree, so add() did nothing. Nodes: the node holding it. */
    DUPLICATE,
    /** A new root was created above the old one. Nodes: the new root. */
    NEW_ROOT,
    /** A full node was split; key is the median moved up. Nodes: left half, new right half, parent. */
    SPLIT,
    /** The key was inserted into a leaf. Nodes: the leaf. */
    INSERT,
    /** The key was removed from a leaf. Nodes: the leaf. */
    REMOVE,
    /** An internal key was overwritten by its predecessor (key). Nodes: the node, the left child. */
    REPLACE_WITH_PREDECESSOR,
    /** An internal key was overwritten by its successor (key). Nodes: the node, the right child. */
    REPLACE_WITH_SUCCESSOR,
    /** A key rotated from the left sibling through the parent into the child. Nodes: parent, child, left sibling. */
    BORROW_FROM_LEFT,
    /** A key rotated from the right sibling through the parent into the child. Nodes: parent, child, right sibling. */
    BORROW_FROM_RIGHT,
    /** Two children and their separator (key) became one node. Nodes: parent, merged node. */
    MERGE,
    /** The empty root was dropped and its only child became the root. Nodes: the new root. */
    ROOT_COLLAPSE
}
