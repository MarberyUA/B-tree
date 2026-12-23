package com.practice;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static com.practice.StepType.BORROW_FROM_RIGHT;
import static com.practice.StepType.DUPLICATE;
import static com.practice.StepType.FOUND;
import static com.practice.StepType.INSERT;
import static com.practice.StepType.MERGE;
import static com.practice.StepType.NEW_ROOT;
import static com.practice.StepType.NOT_FOUND;
import static com.practice.StepType.REMOVE;
import static com.practice.StepType.REPLACE_WITH_PREDECESSOR;
import static com.practice.StepType.ROOT_COLLAPSE;
import static com.practice.StepType.SPLIT;
import static com.practice.StepType.VISIT;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BTreeListenerTest {

    private record Step(StepType type, int key) {
    }

    private final List<Step> steps = new ArrayList<>();

    private BTree recordedTree(int... values) {
        BTree tree = new BTree(2);
        for (int value : values) {
            tree.add(value);
        }
        tree.setListener((type, key, nodeIds) -> steps.add(new Step(type, key)));
        return tree;
    }

    private List<StepType> types() {
        return steps.stream().map(Step::type).toList();
    }

    @Test
    void insertIntoFullRootReportsNewRootAndSplit() {
        BTree tree = recordedTree(1, 2, 3);

        tree.add(4);

        assertEquals(List.of(NEW_ROOT, SPLIT, VISIT, VISIT, INSERT), types());
        assertEquals(new Step(SPLIT, 2), steps.get(1));
    }

    @Test
    void duplicateIsReportedAndNothingElse() {
        BTree tree = recordedTree(1, 2, 3);

        tree.add(2);

        assertEquals(List.of(DUPLICATE), types());
    }

    @Test
    void searchReportsPathAndResult() {
        BTree tree = recordedTree(1, 2, 3, 4);

        tree.contains(4);
        tree.contains(99);

        assertEquals(List.of(VISIT, VISIT, FOUND, VISIT, VISIT, NOT_FOUND), types());
    }

    @Test
    void deleteFromInternalNodeReportsPredecessorReplacement() {
        BTree tree = recordedTree(31, 20, 15, 100, 13, 501, 200, 1);

        tree.remove(20);

        assertEquals(List.of(VISIT, REPLACE_WITH_PREDECESSOR, VISIT, REMOVE), types());
        assertEquals(15, steps.get(1).key());
    }

    @Test
    void deleteReportsBorrow() {
        BTree tree = recordedTree(1, 2, 3, 4, 5);

        tree.remove(1);

        assertEquals(List.of(VISIT, BORROW_FROM_RIGHT, VISIT, REMOVE), types());
        assertEquals(3, steps.get(1).key());
    }

    @Test
    void deleteReportsMergeAndRootCollapse() {
        BTree tree = recordedTree(1, 2, 3, 4, 4);
        tree.remove(4);
        steps.clear();

        tree.remove(3);

        assertEquals(List.of(VISIT, MERGE, VISIT, REMOVE, ROOT_COLLAPSE), types());
        assertEquals(2, steps.get(1).key());
    }

    @Test
    void deleteOfMissingKeyReportsNotFound() {
        BTree tree = recordedTree(1, 2, 3);

        tree.remove(42);

        assertEquals(List.of(NOT_FOUND), types());
    }

    @Test
    void nodeViewMirrorsTheTree() {
        BTree tree = recordedTree(31, 20, 15, 100, 13, 501, 200, 1);
        NodeView root = tree.root();

        assertArrayEquals(new int[]{20, 100}, root.keys());
        assertEquals(3, root.children().size());
        assertArrayEquals(new int[]{1, 13, 15}, root.children().get(0).keys());
        assertTrue(root.children().get(0).isLeaf());
    }

    @Test
    void nodeIdsStayStableWhenNodesDoNotChange() {
        BTree tree = recordedTree(31, 20, 15, 100, 13, 501, 200, 1);
        int leftId = tree.root().children().get(0).id();

        tree.add(400);

        assertEquals(leftId, tree.root().children().get(0).id());
    }
}
