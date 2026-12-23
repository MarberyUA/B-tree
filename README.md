# B-Tree in Java

A B-tree written from scratch in Java: insert, search and delete, with a console
printer that draws the tree and tests that check every B-tree rule after each operation.

**[▶ Try the interactive visualizer](https://marberyua.github.io/B-tree/)**: insert, delete
and search keys and watch every split, borrow and merge step by step. It runs the same Java
B-tree, compiled to JavaScript with [TeaVM](https://teavm.org).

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

To follow what the tree does, register a listener. It receives every step (visit, split,
borrow, merge, ...) right after it happens:

```java
BTree tree = new BTree(2);
tree.add(1);
tree.add(2);
tree.add(3);                       // the root [1, 2, 3] is now full

tree.setListener((type, key, nodeIds) -> System.out.println(type + " " + key));
tree.add(4);                       // NEW_ROOT 4, SPLIT 2, VISIT 4, VISIT 4, INSERT 4
```

## Visualizer

The [visualizer](https://marberyua.github.io/B-tree/) shows each operation as an animation:
the nodes visited, splits, borrows, merges and root changes, with a step log and a
step-by-step mode.

There is no server. The Java B-tree itself runs in the browser:

```
  BTree.java ──► BTreeWeb.java ──── TeaVM ────► btree.js ◄──── app.ts (TypeScript UI)
  (algorithm,    (records each step              (ES module)     draws the tree as SVG and
   emits steps)   + tree snapshot as JSON)                       animates from step to step
```

1. `BTree` reports every step to a `BTreeListener`.
2. `BTreeWeb` (in `web/`) records the steps, each with a snapshot of the tree, and returns them as JSON.
3. TeaVM compiles `BTreeWeb` and the B-tree into `btree.js`, a 30 KB JavaScript module.
4. The TypeScript UI calls `insert(42)`, gets the steps back and animates them. Every node
   has a stable id, so it can glide to its new position instead of jumping.

## Project structure

```
src/main/java/com/practice/
├── Tree.java            interface: add, remove, contains
├── BTree.java           the B-tree: insert with splits, delete with borrow/merge, invariant checks
├── BTreeListener.java   receives each step of an operation
├── StepType.java        the kinds of steps (VISIT, SPLIT, BORROW_FROM_LEFT, MERGE, ...)
├── NodeView.java        read-only view of a node, for drawing
├── TreePrinter.java     draws the tree in the console
└── Main.java            console demo
src/test/java/com/practice/
├── BTreeTest.java           unit tests + randomized tests against java.util.TreeSet
└── BTreeListenerTest.java   the steps reported for each kind of operation
web/
├── src/main/java/.../web/   BTreeWeb (the JavaScript API) and StepRecorder (steps -> JSON)
└── ui/                      TypeScript visualizer: layout, SVG renderer, controls
.github/workflows/pages.yml  builds, tests and deploys the visualizer to GitHub Pages
```

## Running

Requires **JDK 17 or newer** (developed on JDK 25). The Gradle wrapper is included, and Gradle
downloads Node.js for the TypeScript build by itself, so nothing else needs to be installed.

```bash
./gradlew test                     # run the tests
./gradlew build                    # compile, test and build the visualizer
./gradlew :web:assembleSite        # build only the visualizer into web/build/site
```

To open the visualizer locally, serve `web/build/site` with any static server, for example
the one that comes with the JDK:

```bash
jwebserver -d "$(pwd)/web/build/site" -p 8000     # then open http://localhost:8000
```

To run the console demo, open the project in IntelliJ IDEA and run `Main`.

## Tests

`BTreeTest` covers each operation and each delete case. It also runs thousands of random
inserts and deletes for several values of `t`, compares the result with `java.util.TreeSet`,
and checks **every** B-tree rule after every single operation (key counts, ordering,
child ranges, leaf depth, size).

`BTreeListenerTest` checks the exact steps reported for splits, borrows, merges, root changes
and searches, which are the steps the visualizer animates.

## Branches

| Branch | Contents |
|---|---|
| `visualizer` | Everything on `main` plus the interactive web visualizer, published to GitHub Pages |
| `main` | Clean implementation, tests, this README |
| `commented` | The same algorithm with step-by-step comments explaining every case, for learning |

## Roadmap

- [x] Interactive web visualizer showing each step of insert (splits) and delete (borrow, merge)
- [ ] B+ tree variant with linked leaves and range queries
