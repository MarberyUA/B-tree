package com.practice;

import java.util.List;

/** Read-only view of a B-tree node, for drawing and serializing the tree. */
public interface NodeView {
    /** Stable id: a node keeps it for its whole life, so a drawing can follow it between steps. */
    int id();

    int[] keys();

    List<NodeView> children();

    boolean isLeaf();
}
