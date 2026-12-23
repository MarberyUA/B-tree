# B-Tree in Java

A B-tree written from scratch in Java: insert, search and delete, with a console
printer that draws the tree and tests that check every B-tree rule after each operation.

```
                             [8]
          ┌───────────────────┴───────────────────┐
         [4]                                [12, 16, 20]
    ┌─────┴─────┐           ┌─────────────┬───────┴─────┬───────────────┐
   [2]         [6]        [10]          [14]          [18]            [22]
 ┌──┴──┐     ┌──┴──┐     ┌──┴───┐      ┌──┴───┐      ┌──┴───┐      ┌────┴─────┐
[1]   [3]   [5]   [7]   [9]   [11]   [13]   [15]   [17]   [19]   [21]   [23, 24, 25]
```
*Keys 1 to 25 inserted in order, minimum degree t = 2.*

## What is a B-tree?

A B-tree is a **self-balancing search tree where each node holds many sorted keys
instead of one**. Wide nodes make the tree very short: with 100 keys per node,
a million keys fit in 3 levels, where a binary tree needs about 20.
That is why databases and file systems use B-trees: each level can be one disk read,
so fewer levels means fewer reads.

(The "B" does not stand for "binary". A B-tree node has many children.)

### The rules

The tree has a **minimum degree `t`** (≥ 2), chosen when it is created. It always keeps these rules:

| Rule | With t = 2 | With t = 3 |
|---|---|---|
| A node holds at most `2t - 1` keys | 3 | 5 |
| A node other than the root holds at least `t - 1` keys | 1 | 2 |
| An internal node with `k` keys has `k + 1` children | 2 to 4 children | 3 to 6 children |
| Keys in a node are sorted, and child `i` holds only keys between `key[i-1]` and `key[i]` | | |
| All leaves are at the same depth | | |

A B-tree with `t = 2` is also called a **2-3-4 tree**.

```
            [20, 100]                 keys < 20 go left,
     ┌──────────┼─────────┐           20..100 go to the middle,
[1, 13, 15]   [31]   [200, 501]       > 100 go right
```

## How the operations work

### Search
Like a binary search tree, but with several keys per node. In each node, find the first
key ≥ the target. Either it **is** the target (found), or its position says which child to go into.
Reaching a leaf without finding it means the key is not in the tree.

### Insert
New keys always go into a **leaf**, at their sorted position. If a node is full, it is **split**:
its middle key moves up into the parent, and the rest becomes two half-full nodes.

```
t = 2, child is full:

   [10, 50]                       [10, 30, 50]
       |            split            /    \
 [20, 30, 40]       ─────►        [20]    [40]
```

This implementation splits **top-down**: on the way down, every full node is split *before*
it is entered, so a split never has to travel back up.

The tree only grows taller when the **root** splits: a new root is created above it.
All leaves move down together, so the tree stays perfectly balanced, with no rotations needed.

### Delete
Removing a key can leave a node with too few keys. The tree fixes this on the way down,
so it never steps into a node that cannot lose a key:

| Case | What happens |
|---|---|
| Key is in a leaf | Remove it |
| Key is in an internal node | Replace it with its predecessor or successor, then delete that one from below. If both neighbour children are minimal, merge them first |
| Next child has only `t - 1` keys | **Borrow** a key from a sibling (rotating it through the parent), or **merge** with a sibling |

```
Borrow (rotate through the parent):            Merge:

     [.., 20, ..]          [.., 15, ..]           [10, 20, 40]          [10, 40]
      /      \     ─────►    /      \                 /  \       ─────►     |
[5, 10, 15]  [30]       [5, 10]  [20, 30]          [15]  [30]          [15, 20, 30]
```

The tree only gets shorter when a merge empties the root: its only child becomes the new root.

## Complexity

For `n` keys and minimum degree `t`:

| Operation | Time | Nodes visited (≈ disk reads) |
|---|---|---|
| Search | O(log n) | O(log_t n) |
| Insert | O(t · log_t n) | O(log_t n) |
| Delete | O(t · log_t n) | O(log_t n) |
| In-order listing | O(n) | O(n / t) |
| Space | O(n) | |

The extra factor `t` comes from shifting keys inside a node. Height is at most `log_t((n + 1) / 2) + 1` levels.

## Usage

```java
BTree tree = new BTree(3);         // minimum degree t = 3 (default is 2)

tree.add(42);
tree.add(7);
tree.add(19);

tree.contains(7);                  // true
tree.remove(7);
tree.toList();                     // [19, 42]
tree.size();                       // 2
tree.height();                     // 1

System.out.println(tree);          // draws the tree
```

Duplicate keys are ignored, and `null` keys are rejected.

## Project structure

```
src/main/java/com/practice/
├── Tree.java          interface: add, remove, contains
├── BTree.java         the B-tree: insert with splits, delete with borrow/merge, invariant checks
├── TreePrinter.java   draws the tree in the console
└── Main.java          demo
src/test/java/com/practice/
└── BTreeTest.java     unit tests + randomized tests against java.util.TreeSet
```

## Running

Requires **JDK 17 or newer** (developed on JDK 25). The Gradle wrapper is included.

```bash
./gradlew test                             # run the tests
./gradlew build                            # compile + test
```

To run the demo, open the project in IntelliJ IDEA and run `Main`.

## Tests

`BTreeTest` covers each operation and each delete case. It also runs thousands of random
inserts and deletes for several values of `t`, compares the result with `java.util.TreeSet`,
and checks **every** B-tree rule after every single operation (key counts, ordering,
child ranges, leaf depth, size).

## Branches

| Branch | Contents |
|---|---|
| `main` | Clean implementation, tests, this README |
| `commented` | The same algorithm with step-by-step comments explaining every case, for learning |

## Roadmap

- [ ] Interactive web visualizer showing each step of insert (splits) and delete (borrow, merge)
- [ ] B+ tree variant with linked leaves and range queries
