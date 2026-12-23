import * as btree from "./btree.js";
import { layoutTree } from "./layout.js";
import { Renderer } from "./renderer.js";
import type { Highlight, OperationResult, Role, Step, TreeNode } from "./types.js";

const EXAMPLE_KEYS = [31, 20, 15, 100, 13, 501, 200, 1];
const MIN_KEY = -9999;
const MAX_KEY = 99999;
/** Animation length per step for speed settings 1 (slow) to 5 (fast). */
const SPEEDS = [1100, 750, 480, 280, 130];
const MAX_LOGGED_OPERATIONS = 25;

const $ = <T extends HTMLElement>(id: string): T => {
  const element = document.getElementById(id);
  if (!element) throw new Error(`#${id} is missing`);
  return element as T;
};

const ui = {
  canvas: $("canvas") as unknown as SVGSVGElement,
  value: $<HTMLInputElement>("value"),
  insert: $<HTMLButtonElement>("insert"),
  remove: $<HTMLButtonElement>("remove"),
  search: $<HTMLButtonElement>("search"),
  random: $<HTMLButtonElement>("random"),
  fill: $<HTMLButtonElement>("fill"),
  clear: $<HTMLButtonElement>("clear"),
  degree: $<HTMLSelectElement>("degree"),
  speed: $<HTMLInputElement>("speed"),
  stepMode: $<HTMLInputElement>("step-mode"),
  next: $<HTMLButtonElement>("next"),
  skip: $<HTMLButtonElement>("skip"),
  message: $("message"),
  log: $("log"),
  size: $("stat-size"),
  height: $("stat-height"),
  limits: $("stat-limits"),
};

const renderer = new Renderer(ui.canvas);
const NO_HIGHLIGHT: Highlight = { nodes: new Map(), key: null };

let busy = false;
let skipRequested = false;
let continueStep: (() => void) | null = null;
let currentTree: TreeNode = { id: 0, keys: [], children: [] };

// ---------------------------------------------------------------- operations

async function run(title: string, call: () => string): Promise<void> {
  if (busy) return;
  setBusy(true);
  const result = JSON.parse(call()) as OperationResult;
  const entries = logOperation(title, result.steps);

  try {
    for (let i = 0; i < result.steps.length && !skipRequested; i++) {
      const step = result.steps[i];
      entries.forEach((entry, j) => entry.classList.toggle("current", j === i));
      scrollLogTo(entries[i]);
      ui.message.textContent = step.message;
      ui.message.dataset.type = step.type;

      await renderer.animateTo(layoutTree(step.tree), highlightFor(step), duration());
      await pause();
    }
  } finally {
    entries.forEach((entry) => entry.classList.remove("current"));
    if (result.steps.length === 0) {
      ui.message.textContent = "Ready";
      delete ui.message.dataset.type;
    }
    await showTree(result, skipRequested ? 0 : duration() / 2);
    setBusy(false);
  }
}

async function showTree(result: OperationResult, durationMs: number): Promise<void> {
  currentTree = result.tree;
  ui.size.textContent = String(result.size);
  ui.height.textContent = String(result.height);
  ui.limits.textContent = `${result.t - 1} – ${2 * result.t - 1}`;
  await renderer.animateTo(layoutTree(result.tree), NO_HIGHLIGHT, durationMs);
}

function readValue(): number | null {
  const value = Number(ui.value.value.trim());
  if (ui.value.value.trim() === "" || !Number.isInteger(value) || value < MIN_KEY || value > MAX_KEY) {
    ui.value.classList.add("invalid");
    ui.message.textContent = `Enter a whole number from ${MIN_KEY} to ${MAX_KEY}`;
    ui.message.dataset.type = "NOT_FOUND";
    ui.value.focus();
    return null;
  }
  ui.value.classList.remove("invalid");
  return value;
}

function withValue(action: (key: number) => void): void {
  const key = readValue();
  if (key !== null) action(key);
}

function keysIn(node: TreeNode): Set<number> {
  const keys = new Set<number>(node.keys);
  node.children.forEach((child) => keysIn(child).forEach((key) => keys.add(key)));
  return keys;
}

function randomNewKey(): number {
  const existing = keysIn(currentTree);
  const range = Math.max(100, existing.size * 3);
  for (let attempt = 0; attempt < 1000; attempt++) {
    const key = 1 + Math.floor(Math.random() * range);
    if (!existing.has(key)) return key;
  }
  return range + 1;
}

// ---------------------------------------------------------------- highlighting

function highlightFor(step: Step): Highlight {
  const nodes = new Map<number, Role>();
  const [first, second, third] = step.nodes;
  const mark = (id: number | undefined, role: Role): void => {
    if (id !== undefined) nodes.set(id, role);
  };

  switch (step.type) {
    case "VISIT":
      mark(first, "visit");
      break;
    case "FOUND":
    case "DUPLICATE":
      mark(first, "found");
      break;
    case "NEW_ROOT":
    case "ROOT_COLLAPSE":
      mark(first, "root");
      break;
    case "SPLIT":
      mark(first, "split");
      mark(second, "split");
      mark(third, "split");
      break;
    case "INSERT":
      mark(first, "insert");
      break;
    case "REMOVE":
      mark(first, "remove");
      break;
    case "REPLACE_WITH_PREDECESSOR":
    case "REPLACE_WITH_SUCCESSOR":
      mark(first, "found");
      mark(second, "visit");
      break;
    case "BORROW_FROM_LEFT":
    case "BORROW_FROM_RIGHT":
      mark(first, "borrow");
      mark(second, "borrow");
      mark(third, "borrow");
      break;
    case "MERGE":
      mark(first, "merge");
      mark(second, "merge");
      break;
    case "NOT_FOUND":
      break;
  }
  return { nodes, key: step.key };
}

// ---------------------------------------------------------------- playback

function duration(): number {
  return SPEEDS[Number(ui.speed.value) - 1] ?? SPEEDS[2];
}

/** Between steps: wait for "Next" in step-by-step mode, otherwise hold briefly. */
function pause(): Promise<void> {
  if (skipRequested) return Promise.resolve();
  if (ui.stepMode.checked) {
    ui.next.disabled = false;
    return new Promise((resolve) => {
      continueStep = () => {
        continueStep = null;
        ui.next.disabled = true;
        resolve();
      };
    });
  }
  return new Promise((resolve) => setTimeout(resolve, duration() * 0.6));
}

function setBusy(value: boolean): void {
  busy = value;
  skipRequested = false;
  for (const control of [ui.insert, ui.remove, ui.search, ui.random, ui.fill, ui.clear, ui.degree]) {
    control.disabled = value;
  }
  ui.skip.disabled = !value;
  ui.next.disabled = true;
}

// ---------------------------------------------------------------- log

function logOperation(title: string, steps: Step[]): HTMLLIElement[] {
  const operation = document.createElement("li");
  operation.className = "operation";
  const heading = document.createElement("div");
  heading.className = "operation-title";
  heading.textContent = title;
  const list = document.createElement("ol");
  const entries = steps.map((step) => {
    const entry = document.createElement("li");
    entry.className = `step step-${step.type.toLowerCase()}`;
    entry.textContent = step.message;
    list.append(entry);
    return entry;
  });
  operation.append(heading, list);
  ui.log.append(operation);
  while (ui.log.children.length > MAX_LOGGED_OPERATIONS) {
    ui.log.firstElementChild?.remove();
  }
  scrollLogTo(operation);
  return entries;
}

/** Scrolls only the log list (scrollIntoView would also scroll the page). */
function scrollLogTo(element: HTMLElement | undefined): void {
  if (!element) return;
  const top = element.offsetTop;
  const bottom = top + element.offsetHeight;
  if (top < ui.log.scrollTop || bottom > ui.log.scrollTop + ui.log.clientHeight) {
    ui.log.scrollTop = top - ui.log.clientHeight / 3;
  }
}

// ---------------------------------------------------------------- wiring

ui.insert.addEventListener("click", () => withValue((key) => run(`insert(${key})`, () => btree.insert(key))));
ui.remove.addEventListener("click", () => withValue((key) => run(`delete(${key})`, () => btree.remove(key))));
ui.search.addEventListener("click", () => withValue((key) => run(`search(${key})`, () => btree.search(key))));
ui.random.addEventListener("click", () => {
  const key = randomNewKey();
  ui.value.value = String(key);
  run(`insert(${key})`, () => btree.insert(key));
});
ui.fill.addEventListener("click", () => {
  btree.reset(Number(ui.degree.value));
  const keys = Array.from({ length: 20 }, (_, i) => i + 1);
  run("insert 1 … 20 (no steps)", () => btree.insertAll(Int32Array.from(keys)));
});
ui.clear.addEventListener("click", () => run("clear", () => btree.reset(Number(ui.degree.value))));
ui.degree.addEventListener("change", () =>
  run(`new tree, t = ${ui.degree.value}`, () => btree.reset(Number(ui.degree.value))));

ui.next.addEventListener("click", () => continueStep?.());
ui.skip.addEventListener("click", () => {
  skipRequested = true;
  continueStep?.();
});
ui.stepMode.addEventListener("change", () => {
  if (!ui.stepMode.checked) continueStep?.();
});
ui.value.addEventListener("input", () => ui.value.classList.remove("invalid"));
ui.value.addEventListener("keydown", (event) => {
  if (event.key === "Enter") ui.insert.click();
});
window.addEventListener("resize", () => renderer.refit());
document.addEventListener("keydown", (event) => {
  if (event.key === "ArrowRight" && !ui.next.disabled) {
    event.preventDefault();
    continueStep?.();
  }
});

// Start with the example tree from the README.
btree.reset(2);
const initial = JSON.parse(btree.insertAll(Int32Array.from(EXAMPLE_KEYS))) as OperationResult;
setBusy(false);
void showTree(initial, 0);
ui.message.textContent = "Type a number and press Insert, or try Random";
