import { NODE_HEIGHT, type Layout, type NodeBox } from "./layout.js";
import type { Highlight } from "./types.js";

const SVG_NS = "http://www.w3.org/2000/svg";
const MAX_ZOOM = 1.3;

interface Frame {
  x: number;
  y: number;
  width: number;
  opacity: number;
}

interface NodeElement {
  group: SVGGElement;
  outline: SVGRectElement;
  cells: SVGGElement;
  keysSignature: string;
}

interface ViewBox {
  x: number;
  y: number;
  width: number;
  height: number;
}

const easeInOut = (t: number): number => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2);
const lerp = (a: number, b: number, t: number): number => a + (b - a) * t;

function svg<K extends keyof SVGElementTagNameMap>(tag: K, attrs: Record<string, string | number> = {}): SVGElementTagNameMap[K] {
  const element = document.createElementNS(SVG_NS, tag);
  for (const [name, value] of Object.entries(attrs)) {
    element.setAttribute(name, String(value));
  }
  return element;
}

/**
 * Draws the tree into an SVG and animates between layouts: every node keeps its id,
 * so it glides from its old position to its new one; new nodes fade in, removed ones fade out.
 */
export class Renderer {
  private readonly edgeLayer = svg("g", { class: "edges" });
  private readonly nodeLayer = svg("g", { class: "nodes" });
  private readonly elements = new Map<number, NodeElement>();
  private frames = new Map<number, Frame>();
  private layout: Layout | null = null;
  private viewBox: ViewBox = { x: 0, y: 0, width: 300, height: 120 };
  private animation = 0;

  constructor(private readonly root: SVGSVGElement) {
    root.append(this.edgeLayer, this.nodeLayer);
  }

  /** Animates from what is on screen now to {@code layout}. Resolves when the motion ends. */
  animateTo(layout: Layout, highlight: Highlight, durationMs: number): Promise<void> {
    cancelAnimationFrame(this.animation);

    const from = new Map(this.frames);
    const fromView = { ...this.viewBox };
    const toView = this.viewFor(layout);
    this.layout = layout;

    for (const box of layout.boxes.values()) {
      this.syncNode(box, layout.cellWidth, highlight);
      if (!from.has(box.id)) {
        from.set(box.id, { x: box.x, y: box.y, width: box.width, opacity: 0 });
      }
    }
    const leaving = [...this.elements.keys()].filter((id) => !layout.boxes.has(id));

    return new Promise((resolve) => {
      const start = performance.now();
      const tick = (now: number): void => {
        const t = durationMs <= 0 ? 1 : Math.min(1, (now - start) / durationMs);
        const k = easeInOut(t);

        const frames = new Map<number, Frame>();
        for (const box of layout.boxes.values()) {
          const a = from.get(box.id)!;
          frames.set(box.id, {
            x: lerp(a.x, box.x, k),
            y: lerp(a.y, box.y, k),
            width: lerp(a.width, box.width, k),
            opacity: lerp(a.opacity, 1, k),
          });
        }
        for (const id of leaving) {
          const a = from.get(id);
          if (a) {
            frames.set(id, { ...a, opacity: lerp(a.opacity, 0, k) });
          }
        }
        this.frames = frames;
        this.viewBox = {
          x: lerp(fromView.x, toView.x, k),
          y: lerp(fromView.y, toView.y, k),
          width: lerp(fromView.width, toView.width, k),
          height: lerp(fromView.height, toView.height, k),
        };
        this.draw();

        if (t < 1) {
          this.animation = requestAnimationFrame(tick);
        } else {
          for (const id of leaving) {
            this.elements.get(id)?.group.remove();
            this.elements.delete(id);
            this.frames.delete(id);
          }
          resolve();
        }
      };
      this.animation = requestAnimationFrame(tick);
    });
  }

  /** Re-fits the current drawing to the canvas, e.g. after the window was resized. */
  refit(): void {
    if (!this.layout) return;
    this.viewBox = this.viewFor(this.layout);
    this.draw();
  }

  /**
   * The visible area: the whole tree, centered, never zoomed in more than MAX_ZOOM
   * (so a tiny tree is not blown up to fill the canvas).
   */
  private viewFor(layout: Layout): ViewBox {
    const canvasWidth = this.root.clientWidth || layout.width;
    const canvasHeight = this.root.clientHeight || layout.height;
    const width = Math.max(layout.width, canvasWidth / MAX_ZOOM);
    const height = Math.max(layout.height, canvasHeight / MAX_ZOOM);
    return { x: (layout.width - width) / 2, y: 0, width, height };
  }

  private draw(): void {
    const { x, y, width, height } = this.viewBox;
    this.root.setAttribute("viewBox", `${x} ${y} ${width} ${height}`);

    for (const [id, frame] of this.frames) {
      const element = this.elements.get(id);
      if (!element) continue;
      element.group.setAttribute("transform", `translate(${frame.x} ${frame.y})`);
      element.group.style.opacity = String(frame.opacity);
      element.outline.setAttribute("width", String(frame.width));
    }

    this.edgeLayer.replaceChildren();
    if (!this.layout) return;
    for (const edge of this.layout.edges) {
      const parent = this.frames.get(edge.parent);
      const child = this.frames.get(edge.child);
      const parentBox = this.layout.boxes.get(edge.parent);
      if (!parent || !child || !parentBox) continue;

      const slots = Math.max(1, parentBox.keys.length);
      const inset = edge.slot === 0 ? 5 : edge.slot === slots ? -5 : 0;
      const x1 = parent.x + (parent.width * edge.slot) / slots + inset;
      const y1 = parent.y + NODE_HEIGHT;
      const x2 = child.x + child.width / 2;
      const y2 = child.y;
      const midY = (y1 + y2) / 2;
      this.edgeLayer.append(svg("path", {
        d: `M ${x1} ${y1} C ${x1} ${midY}, ${x2} ${midY}, ${x2} ${y2}`,
        class: "edge",
        opacity: Math.min(parent.opacity, child.opacity),
      }));
    }
  }

  /** Creates or updates the SVG for one node: its key cells and its highlight. */
  private syncNode(box: NodeBox, cellWidth: number, highlight: Highlight): void {
    let element = this.elements.get(box.id);
    if (!element) {
      const group = svg("g", { class: "node" });
      const outline = svg("rect", { class: "outline", rx: 8, height: NODE_HEIGHT });
      const cells = svg("g");
      group.append(outline, cells);
      this.nodeLayer.append(group);
      element = { group, outline, cells, keysSignature: "" };
      this.elements.set(box.id, element);
    }

    const role = highlight.nodes.get(box.id);
    element.group.setAttribute("class", role ? `node ${role}` : "node");

    const signature = `${box.keys.join(",")}|${cellWidth}|${role ?? ""}|${highlight.key ?? ""}`;
    if (signature === element.keysSignature) return;
    element.keysSignature = signature;

    element.cells.replaceChildren();
    if (box.keys.length === 0) {
      element.group.classList.add("empty");
      return;
    }
    box.keys.forEach((key, i) => {
      const x = i * cellWidth;
      if (i > 0) {
        element!.cells.append(svg("line", { class: "divider", x1: x, y1: 6, x2: x, y2: NODE_HEIGHT - 6 }));
      }
      const hot = role !== undefined && highlight.key === key;
      if (hot) {
        element!.cells.append(svg("rect", { class: "hot", x: x + 3, y: 3, width: cellWidth - 6, height: NODE_HEIGHT - 6, rx: 5 }));
      }
      const text = svg("text", { x: x + cellWidth / 2, y: NODE_HEIGHT / 2, class: hot ? "key hot-key" : "key" });
      text.textContent = String(key);
      element!.cells.append(text);
    });
  }
}
