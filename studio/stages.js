// The stages of the making (docs/studio.md, "Stages"; tools/storytool/stages.py): where each story is, per language,
// and what's left to do. data.json brings each story's tracks and tasks from the repo; this adds what only Firestore
// knows: the ideas (and their proposed trees), the approvals given on the website and not recorded yet, the pending
// corrections, the notes and the pictures' descriptions waiting for Claude. Pure functions on plain objects.

export const STAGES = ["idea", "story", "images", "audio", "publish"];
export const WHO = ["you", "claude", "codex"];

// The stories written from each idea: idea code -> story.
export function writtenFrom(stories) {
  const found = new Map();
  for (const s of stories) if (s.idea) found.set(s.idea, s);
  return found;
}

function hasTree(idea) {
  return Boolean(idea.nodes) && Object.values(idea.nodes).some((n) => (n.text || "").trim());
}

// Where an idea is (it's no longer one once a story was written from it): "idea" while Claude hasn't proposed trees,
// then "story": a tree to pick, or to write.
export function ideaStage(idea, written) {
  if (written.has(idea.id)) return null;
  const proposals = idea.proposals || [];
  if (proposals.length && Number.isInteger(idea.chosen)) return { stage: "story", note: "write", chosen: idea.chosen };
  if (proposals.length) return { stage: "story", note: "pick", count: proposals.length };
  if (hasTree(idea)) return { stage: "story", note: "drawn" };
  return { stage: "idea", note: "propose" };
}

// Whether something in a language (an idea's, a track's, a task's) is shown when the home page shows one language
// (lang) or all of them (lang empty). What has no language always is.
const inLang = (lang, its) => !lang || !its || its === lang;

// The approvals waiting to be recorded, for one story (and kind and language, if given).
export function pendingFor(approvals, story, what, lang) {
  return (approvals || []).filter((a) => a.story === story && (!what || a.what === what) && (!lang || a.lang === lang));
}

// Every card on the board: one per idea, and one per story and language, in the column of the stage it's at; only
// those in one language, if given. A track published with everything sits in the last column, done.
export function board(stories, ideas, approvals, only = "") {
  const written = writtenFrom(stories);
  const columns = Object.fromEntries(STAGES.map((s) => [s, []]));
  for (const idea of ideas || []) {
    const at = ideaStage(idea, written);
    if (at && inLang(only, idea.lang || "es")) columns[at.stage].push({ kind: "idea", idea, ...at });
  }
  for (const story of stories) {
    for (const [lang, track] of Object.entries(story.tracks || {})) {
      if (!inLang(only, lang)) continue;
      const stage = track.current === "done" ? "publish" : track.current;
      const step = track.current === "done" ? { state: "done" } : track.steps[track.current] || {};
      const approved = pendingFor(approvals, story.id, stage === "publish" ? "publish" : "text", lang).length > 0;
      columns[stage].push({ kind: "track", story, lang, track, stage, step, done: track.current === "done",
        approved: approved && ["story", "publish"].includes(stage), live: track.steps.publish?.note === "live" });
    }
  }
  return columns;
}

// Every task (only those in one language, if given): the repo's (data.json), then what Firestore adds; a task the
// family already approved on the website becomes Claude's, recording it. Sorted by who does it, then by stage.
export function tasks(stories, ideas, approvals, corrections, notes, only = "", briefs = []) {
  const written = writtenFrom(stories);
  const out = [];
  approvals = (approvals || []).filter((a) => inLang(only, a.lang));
  corrections = (corrections || []).filter((c) => inLang(only, c.lang));
  notes = (notes || []).filter((n) => inLang(only, n.lang));
  for (const idea of ideas || []) {
    const at = ideaStage(idea, written);
    if (!at || !inLang(only, idea.lang || "es")) continue;
    if (at.note === "propose") out.push({ who: "claude", what: "propose", stage: "idea", idea });
    else if (at.note === "pick") out.push({ who: "you", what: "pick", stage: "story", idea, count: at.count });
    else out.push({ who: "claude", what: "write-idea", stage: "story", idea });
  }
  for (const story of stories) {
    for (const task of story.tasks || []) {
      if (!inLang(only, task.lang)) continue;
      const waiting = (task.what === "read" && pendingFor(approvals, story.id, "text", task.lang).length) ||
        (task.what === "approve-publish" && pendingFor(approvals, story.id, "publish", task.lang).length);
      if (!waiting) out.push({ ...task, story });
    }
  }
  if (approvals.length) out.push({ who: "claude", what: "approvals", stage: "story", count: approvals.length });
  if (corrections.length) out.push({ who: "claude", what: "corrections", stage: "story", count: corrections.length });
  const noted = new Map();
  for (const n of notes) noted.set(n.story, (noted.get(n.story) || 0) + 1);
  for (const [sid, count] of noted) {
    const story = stories.find((s) => s.id === sid);
    if (story) out.push({ who: "claude", what: "notes", stage: "story", story, count });
  }
  // A picture's description (the same in every language) waits for Claude to follow it in the story's shots.
  const described = new Map();
  for (const b of briefs || []) described.set(b.story, (described.get(b.story) || 0) + 1);
  for (const [sid, count] of described) {
    const story = stories.find((s) => s.id === sid);
    if (story) out.push({ who: "claude", what: "briefs", stage: "images", story, count });
  }
  const rank = (t) => WHO.indexOf(t.who) * 10 + STAGES.indexOf(t.stage);
  return out.map((t, i) => ({ ...t, i })).sort((a, b) => rank(a) - rank(b) || a.i - b.i);
}
