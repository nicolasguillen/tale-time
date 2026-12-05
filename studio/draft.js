// An idea on Tale Time Studio (docs/studio.md, "Ideas"): a title, what it's about, its category and character, then
// Claude's proposed trees (`proposals`: [{name, summary, start, nodes}], written by `uv run story drafts propose`) and
// its own tree, once one is picked (`chosen`, its index) or drawn by hand, to change before Claude writes the story.
// A tree's nodes have the story format's shape (docs/story-format.md), so it's drawn like a story's: a page has `text`
// (in a proposal, its beat) and `next`, a choice adds `question` and two `options` ({label, target}), an ending has
// `ending` ({kind, title}). What a tree being changed can have and a story can't: a page that doesn't go on yet (no
// `next`), a choice that leads nowhere yet (an empty `target`), and pages no path reaches. These are pure functions on
// a plain object; app.js keeps it in Firestore (`drafts`).

// The launch plan's categories and their budgets (plan.md §4): the same as the pipeline's, tools/storytool/budgets.py.
// "Pages" counts every page, choice and ending.
export const CATEGORIES = {
  intro: { name: { es: "Intro", en: "Intro" }, ages: null, words: [10, 30], perPath: [4, 7], forksPerPath: [1, 1], pages: [5, 9], endings: [2, 2] },
  "2-3": { name: { es: "Principiante", en: "Beginner" }, ages: "2–3", words: [5, 20], perPath: [5, 7], forksPerPath: [1, 2], pages: [8, 12], endings: [2, 2] },
  "4-5": { name: { es: "Avanzado", en: "Advanced" }, ages: "4–5", words: [20, 50], perPath: [6, 10], forksPerPath: [2, 3], pages: [10, 20], endings: [3, 4] },
  "6-8": { name: { es: "Muy avanzado", en: "Very advanced" }, ages: "6–8", words: [50, 100], perPath: [8, 14], forksPerPath: [3, 5], pages: [18, 28], endings: [4, 6] },
};

export const ENDING_KINDS = ["happy", "cozy", "silly", "best"];

// What an idea keeps (the rest of its document says who made it and when).
const CONTENT = ["title", "idea", "category", "character", "lang", "start", "nodes", "proposals", "chosen"];

// A new idea: no tree yet (Claude proposes them).
export function blank(title) {
  return { title, idea: "", category: "4-5", character: "", lang: "es" };
}

// A tree of its own, drawn by hand from a first empty page.
export function drawOwn(d) {
  d.start = "p1";
  d.nodes = { p1: { text: "" } };
  d.chosen = null;
}

// Picks one of Claude's proposals: its tree becomes the idea's own, to change.
export function pick(d, i) {
  const proposal = d.proposals?.[i];
  if (!proposal) return false;
  d.chosen = i;
  d.start = proposal.start;
  d.nodes = JSON.parse(JSON.stringify(proposal.nodes || {}));
  return true;
}

// The same JSON, whatever order Firestore gives a map's keys in.
function canonical(value) {
  if (Array.isArray(value)) return `[${value.map(canonical).join(",")}]`;
  if (value && typeof value === "object") {
    return `{${Object.keys(value).sort().map((k) => `${JSON.stringify(k)}:${canonical(value[k])}`).join(",")}}`;
  }
  return JSON.stringify(value ?? null);
}

// The idea's tree is still the proposal it picked, as Claude wrote it.
export function asProposed(d) {
  const proposal = Number.isInteger(d.chosen) ? d.proposals?.[d.chosen] : null;
  return Boolean(proposal) && proposal.start === d.start && canonical(proposal.nodes) === canonical(d.nodes);
}

export function content(data) {
  const out = {};
  for (const key of CONTENT) if (key in data) out[key] = data[key];
  return JSON.parse(JSON.stringify(out));
}

// A new page's id: p1, p2…, one more than the highest so far (an id is never handed out twice in a row).
export function newId(d) {
  let max = 0;
  for (const id of Object.keys(d.nodes)) {
    const m = /^p(\d+)$/.exec(id);
    if (m) max = Math.max(max, Number(m[1]));
  }
  return `p${max + 1}`;
}

export function nodeKind(node) {
  return node.ending ? "ending" : node.options ? "fork" : "page";
}

// Where a node goes on: "next" for a page, 0 and 1 for a choice's two options, nothing for an ending.
export function slots(node) {
  return node.ending ? [] : node.options ? [0, 1] : ["next"];
}

export function target(node, slot) {
  return slot === "next" ? node.next : node.options?.[slot]?.target;
}

function setTarget(node, slot, id) {
  if (slot === "next") {
    if (id) node.next = id;
    else delete node.next;
  } else {
    node.options[slot].target = id || "";
  }
}

export function goesTo(d, id) {
  const node = d.nodes[id];
  return node ? slots(node).map((s) => target(node, s)).filter((t) => t && t in d.nodes) : [];
}

export function parents(d, id) {
  return Object.keys(d.nodes).filter((p) => goesTo(d, p).includes(id));
}

// Every node a path from the first page reaches, leaving out `without` (and what only it leads to).
export function reachable(d, without) {
  const seen = new Set();
  const stack = d.start in d.nodes && d.start !== without ? [d.start] : [];
  while (stack.length) {
    const id = stack.pop();
    if (seen.has(id)) continue;
    seen.add(id);
    for (const c of goesTo(d, id)) if (c !== without && !seen.has(c)) stack.push(c);
  }
  return seen;
}

// Every node reachable from `id`, itself included.
export function below(d, id) {
  const seen = new Set();
  const stack = [id];
  while (stack.length) {
    const n = stack.pop();
    if (seen.has(n) || !(n in d.nodes)) continue;
    seen.add(n);
    stack.push(...goesTo(d, n));
  }
  return seen;
}

// Every node that leads to `id`, itself included.
export function above(d, id) {
  const seen = new Set();
  const stack = [id];
  while (stack.length) {
    const n = stack.pop();
    if (seen.has(n)) continue;
    seen.add(n);
    stack.push(...parents(d, n));
  }
  return seen;
}

// The pages that only `id` leads to: deleting it would leave them unreached.
export function onlyThrough(d, id) {
  if (id === d.start) return [];
  const still = reachable(d, id);
  return [...below(d, id)].filter((n) => n !== id && !still.has(n));
}

// A path can't go back to a page it came through (a story always moves on), and a choice's two cards lead to two
// different pages.
export function canLink(d, id, slot, to) {
  const node = d.nodes[id];
  if (!node || !(to in d.nodes) || to === id || above(d, id).has(to)) return false;
  if (slot !== "next" && node.options?.[1 - slot]?.target === to) return false;
  return true;
}

// Changes -------------------------------------------------------------------------------------------------------------

// A new page where `id` goes on. If it already went somewhere, the new page goes there in turn (a page in between).
export function addPage(d, id, slot) {
  const node = d.nodes[id];
  if (!node || !slots(node).includes(slot)) return null;
  const fresh = newId(d);
  const was = target(node, slot);
  d.nodes[fresh] = was && was in d.nodes ? { text: "", next: was } : { text: "" };
  setTarget(node, slot, fresh);
  return fresh;
}

export function link(d, id, slot, to) {
  if (!canLink(d, id, slot, to)) return false;
  setTarget(d.nodes[id], slot, to);
  return true;
}

export function unlink(d, id, slot) {
  const node = d.nodes[id];
  if (node && slots(node).includes(slot)) setTarget(node, slot, "");
}

// A page becomes a choice (its next page is option A's), an ending, or a plain page again (option A's page, if any, is
// its next). Words already written stay.
export function setKind(d, id, kind) {
  const node = d.nodes[id];
  if (!node || nodeKind(node) === kind) return;
  const outs = slots(node).map((s) => target(node, s)).filter((t) => t && t in d.nodes);
  delete node.next;
  delete node.question;
  delete node.options;
  delete node.ending;
  if (kind === "page" && outs[0]) node.next = outs[0];
  if (kind === "fork") {
    node.question = "";
    node.options = [{ label: "", target: outs[0] || "" }, { label: "", target: outs[1] || "" }];
  }
  if (kind === "ending") node.ending = { kind: "happy", title: "" };
}

// Deletes a page (never the first), and with `alsoBelow` every page only it led to. A plain page taken out of a chain
// leaves it joined: what led to it leads to its next page. Otherwise what led to the pages deleted goes nowhere now.
export function remove(d, id, alsoBelow = false) {
  if (id === d.start || !(id in d.nodes)) return [];
  const node = d.nodes[id];
  const gone = [id, ...(alsoBelow ? onlyThrough(d, id) : [])];
  const bridge = !alsoBelow && nodeKind(node) === "page" && node.next in d.nodes ? node.next : "";
  for (const g of gone) delete d.nodes[g];
  for (const other of Object.values(d.nodes)) {
    for (const s of slots(other)) {
      if (!gone.includes(target(other, s))) continue;
      const sibling = s === "next" ? "" : other.options[1 - s].target;
      setTarget(other, s, bridge && bridge !== sibling ? bridge : "");
    }
  }
  return gone;
}

// One field of the draft ("title", "idea", "category", "character") or of a page ("text", "question", "optionA",
// "optionB", "endingTitle", "endingKind").
export function setField(d, id, field, value) {
  if (!id) {
    if (!["title", "idea", "category", "character"].includes(field)) return false;
    d[field] = value;
    return true;
  }
  const node = d.nodes?.[id];
  if (!node) return false;
  if (field === "text") node.text = value;
  else if (field === "question" && node.options) node.question = value;
  else if ((field === "optionA" || field === "optionB") && node.options) node.options[field === "optionA" ? 0 : 1].label = value;
  else if (field === "endingTitle" && node.ending) node.ending.title = value;
  else if (field === "endingKind" && node.ending && ENDING_KINDS.includes(value)) node.ending.kind = value;
  else return false;
  return true;
}

// Measures -----------------------------------------------------------------------------------------------------------

export function words(text) {
  return String(text || "").split(/\s+/).filter(Boolean).length;
}

export function measure(d) {
  const ids = Object.keys(d.nodes);
  const reached = reachable(d);
  const loose = [];
  for (const id of ids) for (const s of slots(d.nodes[id])) if (!(target(d.nodes[id], s) in d.nodes)) loose.push({ id, slot: s });
  // Complete paths, from the first page to an ending: how many, how many pages and choices each.
  const memo = new Map();
  const walk = (id) => {
    if (memo.has(id)) return memo.get(id);
    memo.set(id, null);
    const node = d.nodes[id];
    let r = null;
    if (node.ending) r = { n: 1, len: [1, 1], forks: [0, 0] };
    else {
      const subs = goesTo(d, id).map(walk).filter(Boolean);
      if (subs.length) {
        const f = node.options ? 1 : 0;
        r = {
          n: subs.reduce((a, s) => a + s.n, 0),
          len: [Math.min(...subs.map((s) => s.len[0])) + 1, Math.max(...subs.map((s) => s.len[1])) + 1],
          forks: [Math.min(...subs.map((s) => s.forks[0])) + f, Math.max(...subs.map((s) => s.forks[1])) + f],
        };
      }
    }
    memo.set(id, r);
    return r;
  };
  const paths = d.start in d.nodes ? walk(d.start) : null;
  return {
    pages: ids.length,
    forks: ids.filter((id) => d.nodes[id].options).length,
    endings: ids.filter((id) => d.nodes[id].ending).length,
    loose,
    lost: ids.filter((id) => !reached.has(id)),
    paths: paths?.n ?? 0,
    perPath: paths?.len ?? null,
    forksPerPath: paths?.forks ?? null,
    words: ids.reduce((a, id) => a + words(d.nodes[id].text), 0),
  };
}

// For the drawing ------------------------------------------------------------------------------------------------------

export const GHOST = "+";

// The draft as the tree draws it: where a page or a choice doesn't go on yet, a ＋ to tap ({ghost: {from, slot}}).
export function drawn(d) {
  const nodes = {};
  const ghosts = {};
  for (const [id, node] of Object.entries(d.nodes)) {
    const copy = { ...node, ...(node.options ? { options: node.options.map((o) => ({ ...o })) } : {}) };
    for (const s of slots(node)) {
      if (target(node, s) in d.nodes) continue;
      const g = `${GHOST}${id}.${s}`;
      ghosts[g] = { ghost: { from: id, slot: s } };
      if (s === "next") copy.next = g;
      else copy.options[s].target = g;
    }
    nodes[id] = copy;
  }
  return { ...d, nodes: { ...nodes, ...ghosts } };
}
