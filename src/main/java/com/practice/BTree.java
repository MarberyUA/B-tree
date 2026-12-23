package com.practice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A B-tree of integers with minimum degree {@code t}.
 * <p>
 * Every node holds at most {@code 2t - 1} keys, and every node except the root
 * holds at least {@code t - 1}. All leaves are at the same depth. Insert and
 * delete are top-down: nodes are split, refilled or merged on the way down,
 * so no operation has to walk back up the tree.
 * <p>
 * Duplicates are ignored and {@code null} keys are rejected.
 */
public class BTree implements Tree<Integer> {
    public static final int DEFAULT_DEGREE = 2;

    private final int t;
    private Node root;
    private int size;
    private int nextNodeId;
    private BTreeListener listener = BTreeListener.NONE;

    public BTree() {
        this(DEFAULT_DEGREE);
    }

    public BTree(int t) {
        if (t < 2) {
            throw new IllegalArgumentException("Minimum degree must be at least 2, got " + t);
        }
        this.t = t;
        this.root = newNode(true);
    }

    /** Reports every step of later operations to {@code listener} (null turns reporting off). */
    public void setListener(BTreeListener listener) {
        this.listener = listener == null ? BTreeListener.NONE : listener;
    }

    /** Read-only view of the root, for drawing the tree. */
    public NodeView root() {
        return root;
    }

    @Override
    public boolean contains(Integer value) {
        if (value == null) {
            return false;
        }
        Node current = root;
        while (true) {
            listener.onStep(StepType.VISIT, value, current.id);
            int i = current.indexOf(value);
            if (current.hasKeyAt(i, value)) {
                listener.onStep(StepType.FOUND, value, current.id);
                return true;
            }
            if (current.leaf) {
                listener.onStep(StepType.NOT_FOUND, value);
                return false;
            }
            current = current.children[i];
        }
    }

    @Override
    public void add(Integer value) {
        if (value == null) {
            throw new IllegalArgumentException("null keys are not allowed");
        }
        Node existing = findNode(value);
        if (existing != null) {
            listener.onStep(StepType.DUPLICATE, value, existing.id);
            return;
        }
        if (isFull(root)) {
            Node newRoot = newNode(false);
            newRoot.children[0] = root;
            root = newRoot;
            listener.onStep(StepType.NEW_ROOT, value, newRoot.id);
            splitChild(newRoot, 0);
        }
        insertNonFull(root, value);
        size++;
    }

    @Override
    public void remove(Integer value) {
        if (value == null) {
            return;
        }
        if (findNode(value) == null) {
            listener.onStep(StepType.NOT_FOUND, value);
            return;
        }
        remove(root, value);
        if (root.size == 0 && !root.leaf) {
            root = root.children[0];
            listener.onStep(StepType.ROOT_COLLAPSE, value, root.id);
        }
        size--;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public int degree() {
        return t;
    }

    public int height() {
        int height = 1;
        for (Node node = root; !node.leaf; node = node.children[0]) {
            height++;
        }
        return height;
    }

    /** All keys in ascending order. */
    public List<Integer> toList() {
        List<Integer> keys = new ArrayList<>(size);
        collectInOrder(root, keys);
        return keys;
    }

    // ---------------------------------------------------------------- insert

    private void insertNonFull(Node node, int value) {
        Node current = node;
        while (!current.leaf) {
            listener.onStep(StepType.VISIT, value, current.id);
            int i = current.indexOf(value);
            if (isFull(current.children[i])) {
                splitChild(current, i);
                if (value > current.keys[i]) {
                    i++;
                }
            }
            current = current.children[i];
        }
        listener.onStep(StepType.VISIT, value, current.id);
        current.insertSorted(value);
        listener.onStep(StepType.INSERT, value, current.id);
    }

    /** Splits the full child {@code parent.children[i]} and moves its median up into {@code parent}. */
    private void splitChild(Node parent, int i) {
        Node left = parent.children[i];
        Node right = newNode(left.leaf);
        int median = left.keys[t - 1];

        System.arraycopy(left.keys, t, right.keys, 0, t - 1);
        if (!left.leaf) {
            System.arraycopy(left.children, t, right.children, 0, t);
            Arrays.fill(left.children, t, 2 * t, null);
        }
        left.size = t - 1;
        right.size = t - 1;

        parent.insertKeyWithRightChild(i, median, right);
        listener.onStep(StepType.SPLIT, median, left.id, right.id, parent.id);
    }

    // ---------------------------------------------------------------- delete

    private void remove(Node node, int value) {
        listener.onStep(StepType.VISIT, value, node.id);
        int i = node.indexOf(value);

        if (node.hasKeyAt(i, value)) {
            if (node.leaf) {
                node.removeKeyAt(i);
                listener.onStep(StepType.REMOVE, value, node.id);
            } else {
                removeFromInternal(node, i, value);
            }
            return;
        }

        if (isMinimal(node.children[i])) {
            i = ensureChildCanLoseKey(node, i);
        }
        remove(node.children[i], value);
    }

    private void removeFromInternal(Node node, int i, int value) {
        Node left = node.children[i];
        Node right = node.children[i + 1];

        if (!isMinimal(left)) {
            int predecessor = maxKey(left);
            node.keys[i] = predecessor;
            listener.onStep(StepType.REPLACE_WITH_PREDECESSOR, predecessor, node.id, left.id);
            remove(left, predecessor);
        } else if (!isMinimal(right)) {
            int successor = minKey(right);
            node.keys[i] = successor;
            listener.onStep(StepType.REPLACE_WITH_SUCCESSOR, successor, node.id, right.id);
            remove(right, successor);
        } else {
            merge(node, i);
            remove(left, value);
        }
    }

    /**
     * Gives {@code parent.children[i]} at least {@code t} keys by borrowing from a
     * sibling or merging with one. Returns the index of the child to continue into.
     */
    private int ensureChildCanLoseKey(Node parent, int i) {
        boolean hasLeft = i > 0;
        boolean hasRight = i < parent.size;

        if (hasLeft && !isMinimal(parent.children[i - 1])) {
            borrowFromLeft(parent, i);
            return i;
        }
        if (hasRight && !isMinimal(parent.children[i + 1])) {
            borrowFromRight(parent, i);
            return i;
        }
        if (hasRight) {
            merge(parent, i);
            return i;
        }
        merge(parent, i - 1);
        return i - 1;
    }

    private void borrowFromLeft(Node parent, int i) {
        Node child = parent.children[i];
        Node sibling = parent.children[i - 1];

        child.shiftRight();
        child.keys[0] = parent.keys[i - 1];
        if (!child.leaf) {
            child.children[0] = sibling.children[sibling.size];
            sibling.children[sibling.size] = null;
        }
        child.size++;

        int movedUp = sibling.keys[sibling.size - 1];
        parent.keys[i - 1] = movedUp;
        sibling.size--;
        listener.onStep(StepType.BORROW_FROM_LEFT, movedUp, parent.id, child.id, sibling.id);
    }

    private void borrowFromRight(Node parent, int i) {
        Node child = parent.children[i];
        Node sibling = parent.children[i + 1];

        child.keys[child.size] = parent.keys[i];
        if (!child.leaf) {
            child.children[child.size + 1] = sibling.children[0];
        }
        child.size++;

        int movedUp = sibling.keys[0];
        parent.keys[i] = movedUp;
        sibling.shiftLeft();
        listener.onStep(StepType.BORROW_FROM_RIGHT, movedUp, parent.id, child.id, sibling.id);
    }

    /** Merges {@code children[i]}, the separator {@code keys[i]} and {@code children[i + 1]} into {@code children[i]}. */
    private void merge(Node parent, int i) {
        Node left = parent.children[i];
        Node right = parent.children[i + 1];
        int separator = parent.keys[i];

        left.keys[left.size] = separator;
        System.arraycopy(right.keys, 0, left.keys, left.size + 1, right.size);
        if (!left.leaf) {
            System.arraycopy(right.children, 0, left.children, left.size + 1, right.size + 1);
        }
        left.size += 1 + right.size;

        parent.removeKeyWithRightChild(i);
        listener.onStep(StepType.MERGE, separator, parent.id, left.id);
    }

    private static int maxKey(Node node) {
        Node current = node;
        while (!current.leaf) {
            current = current.children[current.size];
        }
        return current.keys[current.size - 1];
    }

    private static int minKey(Node node) {
        Node current = node;
        while (!current.leaf) {
            current = current.children[0];
        }
        return current.keys[0];
    }

    private Node newNode(boolean leaf) {
        return new Node(nextNodeId++, t, leaf);
    }

    /** Search without reporting steps. */
    private Node findNode(int value) {
        Node current = root;
        while (true) {
            int i = current.indexOf(value);
            if (current.hasKeyAt(i, value)) {
                return current;
            }
            if (current.leaf) {
                return null;
            }
            current = current.children[i];
        }
    }

    private boolean isFull(Node node) {
        return node.size == 2 * t - 1;
    }

    private boolean isMinimal(Node node) {
        return node.size <= t - 1;
    }

    // ---------------------------------------------------------------- traversal

    private static void collectInOrder(Node node, List<Integer> out) {
        for (int i = 0; i < node.size; i++) {
            if (!node.leaf) {
                collectInOrder(node.children[i], out);
            }
            out.add(node.keys[i]);
        }
        if (!node.leaf) {
            collectInOrder(node.children[node.size], out);
        }
    }

    // ---------------------------------------------------------------- invariants

    /** Throws {@link IllegalStateException} if any B-tree rule is broken. */
    void checkInvariants() {
        int[] leafDepth = {-1};
        int counted = checkNode(root, true, Long.MIN_VALUE, Long.MAX_VALUE, 0, leafDepth);
        if (counted != size) {
            throw new IllegalStateException("size is " + size + " but tree holds " + counted + " keys");
        }
    }

    private int checkNode(Node node, boolean isRoot, long min, long max, int depth, int[] leafDepth) {
        if (node.size > 2 * t - 1) {
            throw new IllegalStateException("too many keys in " + node);
        }
        if (!isRoot && node.size < t - 1) {
            throw new IllegalStateException("too few keys in " + node);
        }
        for (int i = 0; i < node.size; i++) {
            if (node.keys[i] <= min || node.keys[i] >= max) {
                throw new IllegalStateException("key out of range in " + node);
            }
            if (i > 0 && node.keys[i - 1] >= node.keys[i]) {
                throw new IllegalStateException("keys not sorted in " + node);
            }
        }

        if (node.leaf) {
            if (leafDepth[0] == -1) {
                leafDepth[0] = depth;
            } else if (leafDepth[0] != depth) {
                throw new IllegalStateException("leaves at different depths");
            }
            return node.size;
        }

        if (node.size == 0) {
            throw new IllegalStateException("internal node without keys");
        }
        int count = node.size;
        for (int i = 0; i <= node.size; i++) {
            if (node.children[i] == null) {
                throw new IllegalStateException("missing child " + i + " of " + node);
            }
            long low = i == 0 ? min : node.keys[i - 1];
            long high = i == node.size ? max : node.keys[i];
            count += checkNode(node.children[i], false, low, high, depth + 1, leafDepth);
        }
        return count;
    }

    // ---------------------------------------------------------------- printing

    @Override
    public String toString() {
        return TreePrinter.print(root);
    }

    // ---------------------------------------------------------------- node

    static final class Node implements NodeView {
        final int id;
        final int[] keys;
        final Node[] children;
        final boolean leaf;
        int size;

        Node(int id, int t, boolean leaf) {
            this.id = id;
            this.keys = new int[2 * t - 1];
            this.children = new Node[2 * t];
            this.leaf = leaf;
        }

        @Override
        public int id() {
            return id;
        }

        @Override
        public int[] keys() {
            return Arrays.copyOf(keys, size);
        }

        @Override
        public List<NodeView> children() {
            return leaf ? List.of() : List.of(Arrays.copyOf(children, size + 1));
        }

        @Override
        public boolean isLeaf() {
            return leaf;
        }

        /** Index of the first key {@code >= value}, or {@code size} if every key is smaller. */
        int indexOf(int value) {
            int i = 0;
            while (i < size && keys[i] < value) {
                i++;
            }
            return i;
        }

        boolean hasKeyAt(int i, int value) {
            return i < size && keys[i] == value;
        }

        void insertSorted(int value) {
            int i = size - 1;
            while (i >= 0 && keys[i] > value) {
                keys[i + 1] = keys[i];
                i--;
            }
            keys[i + 1] = value;
            size++;
        }

        void removeKeyAt(int i) {
            System.arraycopy(keys, i + 1, keys, i, size - i - 1);
            size--;
        }

        void insertKeyWithRightChild(int i, int key, Node rightChild) {
            System.arraycopy(keys, i, keys, i + 1, size - i);
            System.arraycopy(children, i + 1, children, i + 2, size - i);
            keys[i] = key;
            children[i + 1] = rightChild;
            size++;
        }

        void removeKeyWithRightChild(int i) {
            System.arraycopy(keys, i + 1, keys, i, size - i - 1);
            System.arraycopy(children, i + 2, children, i + 1, size - i - 1);
            children[size] = null;
            size--;
        }

        /** Frees index 0 by moving every key (and child) one slot to the right. Size is unchanged. */
        void shiftRight() {
            System.arraycopy(keys, 0, keys, 1, size);
            if (!leaf) {
                System.arraycopy(children, 0, children, 1, size + 1);
            }
        }

        /** Drops the first key (and child) by moving everything one slot to the left. */
        void shiftLeft() {
            System.arraycopy(keys, 1, keys, 0, size - 1);
            if (!leaf) {
                System.arraycopy(children, 1, children, 0, size);
                children[size] = null;
            }
            size--;
        }

        String label() {
            StringBuilder sb = new StringBuilder("[");
            for (int i = 0; i < size; i++) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(keys[i]);
            }
            return sb.append(']').toString();
        }

        @Override
        public String toString() {
            return label();
        }
    }
}
