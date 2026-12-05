// The tree of choices: every page of a story laid out top to bottom, one row per step from the first page. A page
// that several paths reach (a merge) sits below the longest of them. Pure layout, then HTML and SVG for the page.
// A draft's tree (draft.js) also has ＋ nodes ({ghost: {from, slot}}) where a page or a choice doesn't go on yet.
import { esc } from "./markdown.js";

export const NODE_W = 184;
export const NODE_H = 88;
const GAP_X = 228;
const GAP_Y = 132;
const PAD = 28;
// How far an edge that skips rows bows out to pass between the columns, around the pages in its way.
const BOW = GAP_X * 0.75;

export function kind(node) {
  return node.ghost ? "ghost" : node.ending ? "ending" : node.options ? "fork" : "page";
}

export function successors(node) {
  if (node.ending || node.ghost) return [];
  if (node.options) return node.options.map((o) => o.target);
  return [node.next];
}

const mean = (xs) => xs.reduce((a, b) => a + b, 0) / xs.length;

// Positions (in pixels, top-left of each node), the edges and the size of the drawing.
export function layout(doc) {
  const nodes = doc.nodes;
  const next = (id) => successors(nodes[id]).filter((t) => t in nodes);

  // Reading order: depth first from the first page, option A before B, then anything left over.
  const order = [];
  const seen = new Set();
  const visit = (id) => {
    if (seen.has(id) || !(id in nodes)) return;
    seen.add(id);
    order.push(id);
    next(id).forEach(visit);
  };
  visit(doc.start);
  Object.keys(nodes).forEach(visit);
  const rank = new Map(order.map((id, i) => [id, i]));

  const parents = new Map(order.map((id) => [id, []]));
  for (const id of order) for (const t of next(id)) parents.get(t).push(id);

  // Row: the longest way down from the first page (Kahn's order, so every parent is placed before its child).
  const waiting = new Map(order.map((id) => [id, parents.get(id).length]));
  const queue = order.filter((id) => waiting.get(id) === 0);
  const row = new Map(order.map((id) => [id, 0]));
  for (let q = 0; q < queue.length; q++) {
    const id = queue[q];
    for (const t of next(id)) {
      row.set(t, Math.max(row.get(t), row.get(id) + 1));
      waiting.set(t, waiting.get(t) - 1);
      if (waiting.get(t) === 0) queue.push(t);
    }
  }
  const rows = [];
  for (const id of order) (rows[row.get(id)] ||= []).push(id);

  // Column: each row wants its nodes under their parents (going down), then over their children (going up); nodes that
  // want the same spot are pushed one column apart and the row is re-centred on what it wanted.
  const x = new Map();
  const place = (ids, want) => {
    ids.sort((a, b) => want.get(a) - want.get(b) || rank.get(a) - rank.get(b));
    const xs = [];
    ids.forEach((id, i) => { xs[i] = i === 0 ? want.get(id) : Math.max(want.get(id), xs[i - 1] + 1); });
    const shift = mean(ids.map((id, i) => xs[i] - want.get(id)));
    ids.forEach((id, i) => x.set(id, xs[i] - shift));
  };
  for (const ids of rows.filter(Boolean)) {
    place(ids, new Map(ids.map((id) => {
      const placed = parents.get(id).filter((p) => x.has(p));
      return [id, placed.length ? mean(placed.map((p) => x.get(p))) : 0];
    })));
  }
  for (const ids of rows.filter(Boolean).reverse()) {
    place(ids, new Map(ids.map((id) => {
      const below = next(id);
      return [id, below.length ? mean(below.map((c) => x.get(c))) : x.get(id)];
    })));
  }

  const minX = Math.min(...x.values());
  const maxX = Math.max(...x.values());
  const pos = new Map(order.map((id) => [id, { left: PAD + (x.get(id) - minX) * GAP_X, top: PAD + row.get(id) * GAP_Y }]));
  const edges = [];
  for (const id of order) {
    const node = nodes[id];
    if (node.options) node.options.forEach((o, i) => { if (o.target in nodes) edges.push({ from: id, to: o.target, option: i, label: o.label }); });
    else if (!node.ending && node.next in nodes) edges.push({ from: id, to: node.next });
  }
  return {
    order, rows: rows.filter(Boolean), pos, edges, parents,
    width: PAD * 2 + (maxX - minX) * GAP_X + NODE_W,
    height: PAD * 2 + (rows.length - 1) * GAP_Y + NODE_H,
  };
}

// Every node a path to `id` goes through, and every node a path from it can reach.
export function around(doc, lay, id) {
  const up = new Set([id]);
  const down = new Set([id]);
  const stackUp = [id];
  while (stackUp.length) for (const p of lay.parents.get(stackUp.pop()) || []) if (!up.has(p)) { up.add(p); stackUp.push(p); }
  const stackDown = [id];
  while (stackDown.length) {
    for (const c of successors(doc.nodes[stackDown.pop()])) if (c in doc.nodes && !down.has(c)) { down.add(c); stackDown.push(c); }
  }
  return { up, down };
}

export function excerpt(text, max = 70) {
  const t = String(text).replace(/\s+/g, " ").trim();
  return t.length <= max ? t : t.slice(0, t.slice(0, max).lastIndexOf(" ") > 40 ? t.slice(0, max).lastIndexOf(" ") : max) + "…";
}

function edgePath(lay, e) {
  const a = lay.pos.get(e.from);
  const b = lay.pos.get(e.to);
  const x1 = a.left + NODE_W / 2;
  const y1 = a.top + NODE_H;
  const x2 = b.left + NODE_W / 2;
  const y2 = b.top - 6;
  const dy = Math.max(40, (y2 - y1) / 2);
  // An edge to a page further down than the next row (a merge) bows around any page in its straight way.
  let bow = 0;
  for (const [id, p] of lay.pos) {
    if (id === e.from || id === e.to || p.top <= a.top || p.top >= b.top) continue;
    const cx = p.left + NODE_W / 2;
    const lineX = x1 + (x2 - x1) * ((p.top + NODE_H / 2 - y1) / (y2 - y1));
    if (Math.abs(cx - lineX) < NODE_W / 2 + 12) bow = cx > lineX || (cx === lineX && e.option === 0) ? -BOW : BOW;
  }
  const c1 = { x: x1 + bow, y: y1 + dy };
  const c2 = { x: x2 + bow, y: y2 - dy };
  // A choice's label sits on its curve nearer the page it leads to, so a fork's two labels stay apart; on a bowed edge,
  // at the bow, on its outer side.
  const at = bow ? 0.5 : 0.7;
  const along = (p0, k0, k1, p1) => (1 - at) ** 3 * p0 + 3 * (1 - at) ** 2 * at * k0 + 3 * (1 - at) * at ** 2 * k1 + at ** 3 * p1;
  return {
    d: `M${x1} ${y1} C${c1.x} ${c1.y} ${c2.x} ${c2.y} ${x2} ${y2}`,
    mid: { x: along(x1, c1.x, c2.x, x2), y: along(y1, c1.y, c2.y, y2) },
    bow,
  };
}

// The drawing: an SVG of the edges under absolutely placed buttons, one per node. Positions are set by `position()`
// once it's in the page (no inline styles, for the Content-Security-Policy).
export function treeHtml(doc, lay, t) {
  const edges = lay.edges.map((e, i) => {
    const { d } = edgePath(lay, e);
    const ghost = doc.nodes[e.to].ghost ? " ghost" : "";
    return `<path class="edge${e.option !== undefined ? " choice" : ""}${ghost}" data-edge="${i}" d="${d}" marker-end="url(#arrow)"/>`;
  }).join("");
  const labels = lay.edges.map((e, i) => {
    if (e.option === undefined) return "";
    const { mid, bow } = edgePath(lay, e);
    return `<span class="elabel${bow < 0 ? " bow-l" : bow > 0 ? " bow-r" : ""}" data-edge="${i}" data-x="${mid.x}" data-y="${mid.y}" title="${esc(e.label)}"><b>${"AB"[e.option]}</b>${esc(excerpt(e.label, 34)) || "…"}</span>`;
  }).join("");
  const nodes = lay.order.map((id) => {
    const node = doc.nodes[id];
    const k = kind(node);
    const p = lay.pos.get(id);
    if (node.ghost) {
      return `<button type="button" class="tn ghost" data-ghost="${esc(node.ghost.from)}" data-slot="${esc(node.ghost.slot)}" data-x="${p.left}" data-y="${p.top}">` +
        `<span class="plus">＋</span><span>${esc(t.addHere)}</span></button>`;
    }
    const words = node.ending?.title || excerpt(node.text || "");
    const body = `<span class="tx${node.ending?.title ? " end" : ""}${words ? "" : " empty"}">${esc(words || t.empty)}</span>`;
    const badge = k === "fork" ? `<i class="kb">?</i>` : k === "ending" ? `<i class="kb">★</i>` : "";
    const tag = k === "ending" ? `${t.endingKinds[node.ending.kind] || node.ending.kind}` : k === "fork" ? t.fork : id === doc.start ? t.start : "";
    return `<button type="button" class="tn k-${k}${node.ending ? ` e-${esc(node.ending.kind)}` : ""}" data-node="${esc(id)}" data-x="${p.left}" data-y="${p.top}">` +
      `<span class="tid">${badge}<span>${esc(id)}</span>${tag ? `<em>${esc(tag)}</em>` : ""}</span>${body}</button>`;
  }).join("");
  return `<div class="tree" data-w="${lay.width}" data-h="${lay.height}">` +
    `<svg class="edges" width="${lay.width}" height="${lay.height}" viewBox="0 0 ${lay.width} ${lay.height}" aria-hidden="true">` +
    `<defs><marker id="arrow" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="9" markerHeight="9" markerUnits="userSpaceOnUse" orient="auto-start-reverse">` +
    `<path d="M0 0 L10 5 L0 10 z" class="arrowhead"/></marker>` +
    `<marker id="arrow-on" viewBox="0 0 10 10" refX="8" refY="5" markerWidth="9" markerHeight="9" markerUnits="userSpaceOnUse" orient="auto-start-reverse">` +
    `<path d="M0 0 L10 5 L0 10 z" class="arrowhead on"/></marker></defs>${edges}</svg>${labels}${nodes}</div>`;
}

// Every tree in `root` (an idea's page has its own tree and a proposal's).
export function position(root) {
  const trees = root.classList?.contains("tree") ? [root] : root.querySelectorAll(".tree");
  for (const tree of trees) {
    tree.style.width = `${tree.dataset.w}px`;
    tree.style.height = `${tree.dataset.h}px`;
    for (const el of tree.querySelectorAll("[data-x]")) {
      el.style.left = `${el.dataset.x}px`;
      el.style.top = `${el.dataset.y}px`;
    }
  }
}

// Marks the selected node, and the paths through it; everything else fades.
export function highlight(root, doc, lay, id) {
  const tree = root.querySelector(".tree");
  if (!tree) return;
  // Every path goes through the first page, so selecting it marks nothing.
  const focus = Boolean(id) && id !== doc.start;
  const { up, down } = focus ? around(doc, lay, id) : { up: new Set(), down: new Set() };
  tree.classList.toggle("focus", focus);
  for (const el of tree.querySelectorAll(".tn")) {
    const n = el.dataset.node;
    el.classList.toggle("sel", n === id);
    // The ripple of "See in the tree" is for the page it was asked for: off once another is selected, so it doesn't
    // ripple again when this one is selected later.
    if (n !== id) el.classList.remove("arrive");
    el.classList.toggle("on", up.has(n) || down.has(n));
  }
  lay.edges.forEach((e, i) => {
    const on = focus && ((up.has(e.from) && up.has(e.to)) || (down.has(e.from) && down.has(e.to)));
    for (const el of tree.querySelectorAll(`[data-edge="${i}"]`)) {
      el.classList.toggle("on", on);
      if (el.tagName.toLowerCase() === "path") el.setAttribute("marker-end", on ? "url(#arrow-on)" : "url(#arrow)");
    }
  });
}
