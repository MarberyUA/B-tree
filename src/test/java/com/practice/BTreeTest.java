package com.practice;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BTreeTest {

    private static BTree treeOf(int t, int... values) {
        BTree tree = new BTree(t);
        for (int value : values) {
            tree.add(value);
            tree.checkInvariants();
        }
        return tree;
    }

    @Nested
    class Construction {
        @Test
        void newTreeIsEmpty() {
            BTree tree = new BTree();

            assertTrue(tree.isEmpty());
            assertEquals(0, tree.size());
            assertEquals(1, tree.height());
            assertEquals(List.of(), tree.toList());
            assertEquals(BTree.DEFAULT_DEGREE, tree.degree());
            tree.checkInvariants();
        }

        @ParameterizedTest
        @ValueSource(ints = {-1, 0, 1})
        void rejectsDegreeBelowTwo(int t) {
            assertThrows(IllegalArgumentException.class, () -> new BTree(t));
        }
    }

    @Nested
    class Insert {
        @Test
        void keepsKeysSorted() {
            BTree tree = treeOf(2, 31, 20, 15, 100, 13, 501, 200, 1);

            assertEquals(List.of(1, 13, 15, 20, 31, 100, 200, 501), tree.toList());
            assertEquals(8, tree.size());
        }

        @Test
        void ignoresDuplicates() {
            BTree tree = treeOf(2, 5, 5, 3, 5, 3);

            assertEquals(List.of(3, 5), tree.toList());
            assertEquals(2, tree.size());
        }

        @Test
        void rejectsNull() {
            assertThrows(IllegalArgumentException.class, () -> new BTree().add(null));
        }

        @Test
        void splittingFullRootGrowsHeight() {
            BTree tree = treeOf(2, 1, 2, 3);
            assertEquals(1, tree.height());

            tree.add(4);

            assertEquals(2, tree.height());
            tree.checkInvariants();
        }

        @Test
        void handlesNegativeAndExtremeValues() {
            BTree tree = treeOf(2, 0, -7, Integer.MAX_VALUE, Integer.MIN_VALUE, 42);

            assertEquals(List.of(Integer.MIN_VALUE, -7, 0, 42, Integer.MAX_VALUE), tree.toList());
        }

        @ParameterizedTest
        @ValueSource(ints = {2, 3, 5, 10})
        void ascendingInsertsStayBalanced(int t) {
            BTree tree = treeOf(t, IntStream.rangeClosed(1, 1_000).toArray());

            assertEquals(1_000, tree.size());
            assertTrue(tree.height() <= maxHeight(1_000, t),
                    "height " + tree.height() + " is too big for t=" + t);
        }

        /** Upper bound on the height of a B-tree with n keys: log_t((n + 1) / 2) + 1. */
        private int maxHeight(int n, int t) {
            return (int) Math.floor(Math.log((n + 1) / 2.0) / Math.log(t)) + 1;
        }
    }

    @Nested
    class Search {
        @Test
        void findsEveryInsertedKeyAndNothingElse() {
            BTree tree = treeOf(3, IntStream.range(0, 200).map(i -> i * 2).toArray());

            for (int i = 0; i < 400; i++) {
                assertEquals(i % 2 == 0, tree.contains(i), "contains(" + i + ")");
            }
        }

        @Test
        void nullIsNeverContained() {
            assertFalse(treeOf(2, 1, 2, 3).contains(null));
        }
    }

    @Nested
    class Delete {
        @Test
        void fromLeaf() {
            BTree tree = treeOf(2, 31, 20, 15, 100, 13, 501, 200, 1);

            tree.remove(13);

            assertFalse(tree.contains(13));
            assertEquals(List.of(1, 15, 20, 31, 100, 200, 501), tree.toList());
            tree.checkInvariants();
        }

        @Test
        void fromInternalNodeUsesPredecessor() {
            BTree tree = treeOf(2, 31, 20, 15, 100, 13, 501, 200, 1);

            tree.remove(20);

            assertEquals("""
                            [15, 100]
                       ┌────────┼─────────┐
                    [1, 13]   [31]   [200, 501]
                    """, tree.toString());
            tree.checkInvariants();
        }

        @Test
        void mergingAtRootShrinksHeight() {
            BTree tree = treeOf(2, 1, 2, 3, 4);
            assertEquals(2, tree.height());

            tree.remove(4);
            tree.remove(3);

            assertEquals(1, tree.height());
            assertEquals(List.of(1, 2), tree.toList());
            tree.checkInvariants();
        }

        @Test
        void missingKeyIsNoOp() {
            BTree tree = treeOf(2, 1, 2, 3, 4, 5);

            tree.remove(99);
            tree.remove(null);

            assertEquals(List.of(1, 2, 3, 4, 5), tree.toList());
            assertEquals(5, tree.size());
        }

        @ParameterizedTest
        @ValueSource(ints = {2, 3, 4})
        void removingEverythingLeavesEmptyTree(int t) {
            BTree tree = treeOf(t, IntStream.rangeClosed(1, 300).toArray());
            List<Integer> order = new ArrayList<>(tree.toList());
            Collections.shuffle(order, new Random(7));

            for (int value : order) {
                tree.remove(value);
                tree.checkInvariants();
                assertFalse(tree.contains(value));
            }

            assertTrue(tree.isEmpty());
            assertEquals(1, tree.height());
        }
    }

    @Nested
    class Printing {
        @Test
        void emptyTree() {
            assertEquals("[]\n", new BTree().toString());
        }

        @Test
        void drawsParentsCenteredOverChildren() {
            BTree tree = treeOf(2, 31, 20, 15, 100, 13, 501, 200, 1);

            assertEquals("""
                                [20, 100]
                         ┌──────────┼─────────┐
                    [1, 13, 15]   [31]   [200, 501]
                    """, tree.toString());
        }
    }

    /** Random adds and removes compared against java.util.TreeSet, checking every invariant after each step. */
    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4, 5, 8})
    void behavesLikeTreeSetUnderRandomOperations(int t) {
        Random random = new Random(42 + t);

        for (int round = 0; round < 50; round++) {
            BTree tree = new BTree(t);
            TreeSet<Integer> expected = new TreeSet<>();
            int range = 10 + random.nextInt(500);

            for (int step = 0; step < 2_000; step++) {
                int value = random.nextInt(range) - range / 3;
                if (random.nextInt(10) < 6) {
                    tree.add(value);
                    expected.add(value);
                } else {
                    tree.remove(value);
                    expected.remove(value);
                }
                tree.checkInvariants();
            }

            assertEquals(new ArrayList<>(expected), tree.toList());
            assertEquals(expected.size(), tree.size());
        }
    }
}
