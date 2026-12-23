import type { TreeNode } from "./types.js";

export const NODE_HEIGHT = 36;
const LEVEL_GAP = 64;
const SIBLING_GAP = 22;
const MARGIN = 24;

export interface NodeBox {
  id: number;
  keys: number[];
  x: number;
  y: number;
  width: number;
}

/** A pointer from slot {@code slot} of a parent (0 = left of the first key) to a child. */
export interface Edge {
  parent: number;
  slot: number;
  child: number;
}

export interface Layout {
  boxes: Map<number, NodeBox>;
  edges: Edge[];
  width: number;
  height: number;
  cellWidth: number;
}

/** Width of one key cell, wide enough for the longest key in the tree. */
export function cellWidthFor(root: TreeNode): number {
  let longest = 1;
  const visit = (node: TreeNode): void => {
    for (const key of node.keys) {
      longest = Math.max(longest, String(key).length);
    }
    node.children.forEach(visit);
  };
  visit(root);
  return Math.max(34, longest * 9 + 18);
}

/**
 * Places every node: children side by side, each parent centered over its children
 * (the same idea as the Java console printer, in pixels).
 */
export function layoutTree(root: TreeNode): Layout {
  const cellWidth = cellWidthFor(root);
  const boxes = new Map<number, NodeBox>();
  const edges: Edge[] = [];
  const widths = new Map<number, number>();

  const nodeWidth = (node: TreeNode): number => Math.max(1, node.keys.length) * cellWidth;

  const subtreeWidth = (node: TreeNode): number => {
    let width = nodeWidth(node);
    if (node.children.length > 0) {
      const children = node.children.reduce((sum, child) => sum + subtreeWidth(child), 0)
        + SIBLING_GAP * (node.children.length - 1);
      width = Math.max(width, children);
    }
    widths.set(node.id, width);
    return width;
  };

  let depth = 0;
  const place = (node: TreeNode, left: number, level: number): number => {
    depth = Math.max(depth, level);
    const width = widths.get(node.id)!;
    const own = nodeWidth(node);
    const y = MARGIN + level * (NODE_HEIGHT + LEVEL_GAP);

    let center = left + width / 2;
    if (node.children.length > 0) {
      const childrenWidth = node.children.reduce((sum, child) => sum + widths.get(child.id)!, 0)
        + SIBLING_GAP * (node.children.length - 1);
      let x = left + (width - childrenWidth) / 2;
      const centers: number[] = [];
      node.children.forEach((child, slot) => {
        centers.push(place(child, x, level + 1));
        edges.push({ parent: node.id, slot, child: child.id });
        x += widths.get(child.id)! + SIBLING_GAP;
      });
      center = (centers[0] + centers[centers.length - 1]) / 2;
    }

    const x = Math.min(Math.max(center - own / 2, left), left + width - own);
    boxes.set(node.id, { id: node.id, keys: node.keys, x, y, width: own });
    return x + own / 2;
  };

  const total = subtreeWidth(root);
  place(root, MARGIN, 0);

  return {
    boxes,
    edges,
    width: total + MARGIN * 2,
    height: MARGIN * 2 + (depth + 1) * NODE_HEIGHT + depth * LEVEL_GAP,
    cellWidth,
  };
}
