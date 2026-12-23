/** A node of the tree as serialized by the Java StepRecorder. */
export interface TreeNode {
  id: number;
  keys: number[];
  children: TreeNode[];
}

export type StepType =
  | "VISIT"
  | "FOUND"
  | "NOT_FOUND"
  | "DUPLICATE"
  | "NEW_ROOT"
  | "SPLIT"
  | "INSERT"
  | "REMOVE"
  | "REPLACE_WITH_PREDECESSOR"
  | "REPLACE_WITH_SUCCESSOR"
  | "BORROW_FROM_LEFT"
  | "BORROW_FROM_RIGHT"
  | "MERGE"
  | "ROOT_COLLAPSE";

/** One step of an operation, with the tree as it looks right after the step. */
export interface Step {
  type: StepType;
  key: number;
  nodes: number[];
  message: string;
  tree: TreeNode;
}

export interface OperationResult {
  t: number;
  size: number;
  height: number;
  steps: Step[];
  tree: TreeNode;
}

/** How a node is highlighted during a step. */
export type Role = "visit" | "found" | "insert" | "remove" | "split" | "borrow" | "merge" | "root" | "muted";

export interface Highlight {
  /** node id -> role */
  nodes: Map<number, Role>;
  /** key to emphasize inside highlighted nodes */
  key: number | null;
}
