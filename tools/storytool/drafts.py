"""`story drafts`: the ideas on Tale Time Studio, the family's private website (docs/studio.md, "Ideas").

On the website, "+ Nueva idea" starts one (stage 1, stages.py): a title, a category, a character and what it's about.
Claude then proposes two or three trees of choices for it (stage 2: the /new-story skill, "From a studio idea"), the
family picks one on the website and can change it there (a page goes on to another, a choice's two cards lead to two
pages, an ending ends a path), and Claude writes the story from the tree picked. Ideas live in Firestore (`drafts`)
and are never published.

    uv run story drafts                               list them, the last changed first, with where each one is
    uv run story drafts show <idea>                   one idea as Markdown: what it's about, the proposals, the tree
    uv run story drafts propose <idea> --file <json>  put Claude's proposed trees on it (checked first)

`<idea>` is an idea's code (at the bottom of its page on the website; its first characters are enough) or its title.
Only names are printed, never an email: what's printed may end up in the repo, which is public.
"""
import json
from dataclasses import dataclass, field
from pathlib import Path

from . import firestore
from .budgets import BANDS, INTRO_BAND
from .repo import STORIES, load_json

COLLECTION = "drafts"
CATEGORIES = {"intro": "Intro (free, inside the app)", "2-3": "Principiante (2–3)", "4-5": "Avanzado (4–5)",
              "6-8": "Muy avanzado (6–8)"}
BAND = {"intro": INTRO_BAND, "2-3": "2-3", "4-5": "4-5", "6-8": "6-8"}  # a category's budget (budgets.py)
ENDING_KINDS = ("happy", "cozy", "silly", "best")
MAX_PROPOSALS = 4


@dataclass
class Draft:
    id: str
    title: str = ""
    idea: str = ""
    category: str = ""
    character: str = ""
    lang: str = "es"
    start: str = ""
    nodes: dict = field(default_factory=dict)  # the tree: picked from a proposal, or drawn by hand
    proposals: list = field(default_factory=list)  # Claude's: [{name, summary, start, nodes}]
    chosen: int | None = None  # the proposal picked (its index)
    by: str = ""  # the name of who started it
    edited_by: str = ""  # the name of who changed it last
    created: str = ""
    updated: str = ""


def from_document(doc: dict) -> Draft:
    d = firestore.fields(doc)
    return Draft(id=d["id"], title=d.get("title") or "", idea=d.get("idea") or "", category=d.get("category") or "",
                 character=d.get("character") or "", lang=d.get("lang") or "es", start=d.get("start") or "",
                 nodes=d.get("nodes") or {}, proposals=d.get("proposals") or [], chosen=d.get("chosen"),
                 by=d.get("authorName") or "", edited_by=d.get("updatedByName") or "", created=d.get("created") or "",
                 updated=d.get("updated") or "")


def as_draft(proposal: dict, idea: "Draft | None" = None) -> "Draft":
    """A proposal as a draft of its own, to measure and print it with the same functions."""
    return Draft(id=idea.id if idea else "", title=proposal.get("name") or "", category=idea.category if idea else "",
                 start=proposal.get("start") or "", nodes=proposal.get("nodes") or {})


# The tree (the same rules as studio/draft.js) -------------------------------------------------------------------------

def _slots(node: dict) -> list:
    if "ending" in node:
        return []
    return [0, 1] if "options" in node else ["next"]


def _target(node: dict, slot) -> str:
    if slot == "next":
        return node.get("next") or ""
    options = node.get("options") or []
    return (options[slot].get("target") or "") if slot < len(options) else ""


def goes_to(draft: Draft, nid: str) -> list[str]:
    node = draft.nodes.get(nid, {})
    return [t for t in (_target(node, s) for s in _slots(node)) if t in draft.nodes]


def _number(nid: str) -> tuple:
    return (0, int(nid[1:])) if nid[:1] == "p" and nid[1:].isdigit() else (1, nid)


def reading_order(draft: Draft) -> list[str]:
    """Depth first from the first page, choice A before B, then the pages no path reaches."""
    order, seen = [], set()
    stack = [draft.start] if draft.start in draft.nodes else []
    while stack:
        nid = stack.pop()
        if nid in seen:
            continue
        seen.add(nid)
        order.append(nid)
        stack.extend(reversed([t for t in goes_to(draft, nid) if t not in seen]))
    return order + sorted((n for n in draft.nodes if n not in seen), key=_number)


def unreached(draft: Draft) -> list[str]:
    seen = set()
    stack = [draft.start] if draft.start in draft.nodes else []
    while stack:
        nid = stack.pop()
        if nid not in seen:
            seen.add(nid)
            stack.extend(goes_to(draft, nid))
    return sorted((n for n in draft.nodes if n not in seen), key=_number)


def loose_ends(draft: Draft) -> list[str]:
    """What doesn't go on yet, in reading order."""
    found = []
    for nid in reading_order(draft):
        node = draft.nodes[nid]
        for s in _slots(node):
            if _target(node, s) not in draft.nodes:
                found.append(f"{nid} doesn't go on yet" if s == "next" else f"{nid}: choice {'AB'[s]} leads nowhere yet")
    return found


def paths(draft: Draft) -> tuple[int, int, int]:
    """The complete paths, from the first page to an ending: how many, and the fewest and most pages one has."""
    memo: dict[str, tuple | None] = {}

    def walk(nid: str):
        if nid in memo:
            return memo[nid]
        memo[nid] = None  # a loop goes nowhere
        node = draft.nodes[nid]
        if "ending" in node:
            result = (1, 1, 1)
        else:
            subs = [r for r in (walk(t) for t in goes_to(draft, nid)) if r]
            result = (sum(r[0] for r in subs), min(r[1] for r in subs) + 1, max(r[2] for r in subs) + 1) if subs else None
        memo[nid] = result
        return result

    found = walk(draft.start) if draft.start in draft.nodes else None
    return found or (0, 0, 0)


def forks(draft: Draft) -> tuple[int, int]:
    """The fewest and most choices on a complete path."""
    memo: dict[str, tuple | None] = {}

    def walk(nid: str):
        if nid in memo:
            return memo[nid]
        memo[nid] = None
        node = draft.nodes[nid]
        if "ending" in node:
            result = (0, 0)
        else:
            subs = [r for r in (walk(t) for t in goes_to(draft, nid)) if r]
            here = 1 if "options" in node else 0
            result = (min(r[0] for r in subs) + here, max(r[1] for r in subs) + here) if subs else None
        memo[nid] = result
        return result

    return (walk(draft.start) if draft.start in draft.nodes else None) or (0, 0)


def problems(draft: Draft) -> list[str]:
    """What keeps a proposed tree from being a story's shape: anything unfinished, anything outside the category's
    budget (budgets.py; "pages" counts every page, choice and ending)."""
    found = [f"{u}." for u in loose_ends(draft)] + [f"{n} isn't reached from the first page." for n in unreached(draft)]
    if draft.start not in draft.nodes:
        found.append(f"the first page {draft.start or '(none)'} isn't in the tree.")
    for nid in reading_order(draft):
        node = draft.nodes[nid]
        if not (node.get("text") or "").strip():
            found.append(f"{nid} has no beat.")
        if "options" in node:
            if not (node.get("question") or "").strip():
                found.append(f"{nid} has no question.")
            options = node.get("options") or []
            if len(options) != 2 or not all((o.get("label") or "").strip() for o in options):
                found.append(f"{nid} needs two choices, each with its words.")
        if "ending" in node and (node.get("ending") or {}).get("kind") not in ENDING_KINDS:
            found.append(f"{nid}: an ending is {', '.join(ENDING_KINDS)}.")
    budget = BANDS.get(BAND.get(draft.category, ""))
    count, shortest, longest = paths(draft)
    if not count:
        found.append("no path from the first page reaches an ending.")
    if budget and count:
        kinds = [_kind(n) for n in draft.nodes.values()]
        fewest, most = forks(draft)
        checks = [("pages", len(kinds), len(kinds), budget.pages_total),
                  ("endings", kinds.count("ending"), kinds.count("ending"), budget.endings),
                  ("pages on a path", shortest, longest, budget.pages_per_playthrough),
                  ("choices on a path", fewest, most, budget.forks_per_playthrough)]
        for name, low, high, (a, b) in checks:
            if low < a or high > b:
                got = f"{low}" if low == high else f"{low}–{high}"
                found.append(f"{name}: {got}, the category's budget is {a}–{b}.")
    return found


def _kind(node: dict) -> str:
    return "ending" if "ending" in node else "choice" if "options" in node else "page"


def _count(n: int, one: str, many: str) -> str:
    return f"{n} {one if n == 1 else many}"


def shape(draft: Draft) -> str:
    kinds = [_kind(n) for n in draft.nodes.values()]
    count, shortest, longest = paths(draft)
    line = (f"{_count(len(kinds), 'page', 'pages')} ({_count(kinds.count('choice'), 'choice', 'choices')}, "
            f"{_count(kinds.count('ending'), 'ending', 'endings')})")
    if count:
        size = f"{shortest}" if shortest == longest else f"{shortest}–{longest}"
        line += f", {_count(count, 'complete path', 'complete paths')} of {size} pages"
    return line


# Printing -------------------------------------------------------------------------------------------------------------

def _day(stamp: str) -> str:
    return stamp[:10]


def _character(draft: Draft) -> str:
    return {"": "not chosen yet", "other": "another character (a new one)"}.get(draft.character, draft.character)


def written_from(stories: Path = STORIES) -> dict[str, str]:
    """The ideas stories were written from: idea code -> story id (each story's provenance names its idea)."""
    found = {}
    for path in sorted(stories.glob("*/provenance.json")) if stories.is_dir() else []:
        code = load_json(path).get("draft")
        if code:
            found[code] = path.parent.name
    return found


def where(draft: Draft, written: dict[str, str]) -> str:
    """The idea's stage (stages.py): an idea, a tree to pick or to write, or a story already."""
    if draft.id in written:
        return f"written: content/stories/{written[draft.id]}/"
    if draft.chosen is not None and draft.proposals:
        return f"tree {'ABCD'[draft.chosen] if draft.chosen < 4 else draft.chosen} picked: Claude writes the story"
    if draft.proposals:
        return f"{_count(len(draft.proposals), 'proposed tree', 'proposed trees')}: the family picks one on the studio"
    if draft.nodes and any((n.get("text") or "").strip() for n in draft.nodes.values()):
        return "a tree drawn by hand: Claude writes the story from it"
    return "an idea: Claude proposes trees for it"


def summary(draft: Draft, written: dict[str, str] | None = None) -> str:
    loose = len(loose_ends(draft)) + len(unreached(draft))
    bits = [CATEGORIES.get(draft.category, draft.category or "no category"), f"character: {_character(draft)}"]
    if draft.nodes:
        bits.append(shape(draft) + (f", {_count(loose, 'thing', 'things')} not finished" if loose else ""))
    bits.append(where(draft, written or {}))
    changed = " ".join(filter(None, [_day(draft.updated), f"by {draft.edited_by}" if draft.edited_by else ""]))
    return f"{draft.id}  {draft.title or '(untitled)'}\n    " + " · ".join(bits) + (f"\n    changed {changed}" if changed else "")


def markdown(draft: Draft) -> str:
    lines = [f"# {draft.title or '(untitled)'}", "",
             f"Idea `{draft.id}` on Tale Time Studio (never published) · category: "
             f"{CATEGORIES.get(draft.category, draft.category or 'none')} · character: {_character(draft)} · "
             f"language: {draft.lang}"]
    made = [f"started{f' by {draft.by}' if draft.by else ''} on {_day(draft.created)}" if draft.created else "",
            f"last changed{f' by {draft.edited_by}' if draft.edited_by else ''} on {_day(draft.updated)}"
            if draft.updated else ""]
    if any(made):
        said = "; ".join(filter(None, made))
        lines.append(said[0].upper() + said[1:])
    lines += ["", "## The idea", "", draft.idea.strip() or "(none written)"]
    for i, proposal in enumerate(draft.proposals):
        tree = as_draft(proposal, draft)
        picked = " · picked" if draft.chosen == i else ""
        lines += ["", f"## Proposal {'ABCD'[i] if i < 4 else i}: {proposal.get('name') or '(no name)'}{picked}", "",
                  (proposal.get("summary") or "").strip() or "(no summary)", "", shape(tree) + "."]
        if draft.chosen is None:  # once one is picked, its tree is the idea's own, below
            lines += _tree_lines(tree, level="####")
    if not draft.nodes:
        if not draft.proposals:
            lines += ["", "No tree yet: propose two or three (`uv run story drafts propose`)."]
        return "\n".join(lines) + "\n"
    title = "## The tree"
    if draft.chosen is not None and draft.chosen < len(draft.proposals):
        same = draft.nodes == (draft.proposals[draft.chosen].get("nodes") or {})
        title += f" (proposal {'ABCD'[draft.chosen]}, {'as proposed' if same else 'changed on the studio since'})"
    lines += ["", title, "", shape(draft) + "."]
    lines += _tree_lines(draft)
    unfinished = loose_ends(draft) + [f"{n} isn't reached from the first page" for n in unreached(draft)]
    if unfinished:
        lines += ["", "## Not finished", ""] + [f"- {u}." for u in unfinished]
    return "\n".join(lines) + "\n"


def _tree_lines(draft: Draft, level: str = "###") -> list[str]:
    lines = []
    for nid in reading_order(draft):
        node = draft.nodes[nid]
        kind = _kind(node)
        head = f"{level} {nid} · {kind}"
        if kind == "ending":
            head += f" ({node['ending'].get('kind', '')})"
            if node["ending"].get("title"):
                head += f" · “{node['ending']['title']}”"
        if nid == draft.start:
            head += " · first page"
        lines += ["", head, "", (node.get("text") or "").strip() or "(empty)"]
        if kind == "choice":
            lines += ["", f"**{(node.get('question') or '').strip() or '(no question yet)'}**"]
            for i, option in enumerate(node.get("options") or []):
                to = option.get("target") or ""
                lines.append(f"- {'AB'[i]}: {(option.get('label') or '').strip() or '(no label yet)'} → "
                             f"{to if to in draft.nodes else '(leads nowhere yet)'}")
        elif kind == "page":
            to = node.get("next") or ""
            lines += ["", f"→ {to if to in draft.nodes else '(doesn’t go on yet)'}"]
    return lines


# The command ------------------------------------------------------------------------------------------------------------

class Firestore(firestore.Firestore):
    """The `drafts` collection."""

    def drafts(self) -> list[Draft]:
        found = [from_document(doc) for doc in self.query(COLLECTION)]
        return sorted(found, key=lambda d: d.updated, reverse=True)

    def propose(self, draft_id: str, proposals: list[dict]) -> None:
        """Claude's proposed trees on an idea; a tree picked before is unpicked (the tree itself stays)."""
        self.patch(COLLECTION, draft_id, {"proposals": proposals, "chosen": None, "updatedBy": "claude",
                                          "updatedByName": "Claude", "updated": firestore.now()})


def find(drafts: list[Draft], key: str) -> Draft:
    """A draft by its code (or the start of it, 4 characters at least) or its title (or part of it)."""
    key = key.strip().strip("\"'“”«»‘’")
    folded = key.casefold()
    for match in (
        lambda d: d.id == key,
        lambda d: len(key) >= 4 and d.id.startswith(key),
        lambda d: d.title.casefold() == folded,
        lambda d: bool(folded) and folded in d.title.casefold(),
    ):
        found = [d for d in drafts if match(d)]
        if len(found) == 1:
            return found[0]
        if len(found) > 1:
            raise SystemExit(f"“{key}” matches {len(found)} drafts: "
                             + ", ".join(f"{d.id} ({d.title or 'untitled'})" for d in found))
    raise SystemExit(f"No draft “{key}” (`uv run story drafts` lists them)")


def read_proposals(path: Path) -> list[dict]:
    """A file of proposed trees: {"proposals": [{"name", "summary", "start", "nodes"}, …]} (nodes as the studio's
    tree has them: a page's `text` is its beat)."""
    doc = json.loads(path.read_text(encoding="utf-8"))
    proposals = doc.get("proposals") if isinstance(doc, dict) else doc
    if not isinstance(proposals, list) or not proposals:
        raise SystemExit(f"{path}: no proposals (expected {{\"proposals\": [...]}})")
    keep = ("name", "summary", "start", "nodes")
    return [{k: p[k] for k in keep if k in p} for p in proposals]


def propose(draft: Draft, proposals: list[dict]) -> list[str]:
    """What's wrong with these proposals for this idea, proposal by proposal (nothing: they can go on it)."""
    found = []
    if not 1 <= len(proposals) <= MAX_PROPOSALS:
        found.append(f"propose 1 to {MAX_PROPOSALS} trees, not {len(proposals)}.")
    for i, p in enumerate(proposals[:MAX_PROPOSALS]):
        label = f"proposal {'ABCD'[i]}"
        if not (p.get("name") or "").strip():
            found.append(f"{label}: it has no name.")
        if not (p.get("summary") or "").strip():
            found.append(f"{label}: it has no summary.")
        found += [f"{label}: {problem}" for problem in problems(as_draft(p, draft))]
    return found


def run(action: str, key: str = "", store: Firestore | None = None, file: Path | None = None,
        stories: Path = STORIES) -> int:
    store = store or Firestore()
    drafts = store.drafts()
    if action in ("show", "propose") and not key:
        raise SystemExit(f"Name the idea: `uv run story drafts {action} <code or title>`")
    if action == "show":
        print(markdown(find(drafts, key)), end="")
        return 0
    if action == "propose":
        if file is None:
            raise SystemExit("Give the proposals: `uv run story drafts propose <idea> --file proposals.json`")
        draft = find(drafts, key)
        proposals = read_proposals(file)
        wrong = propose(draft, proposals)
        if wrong:
            print(f"Not proposed: {len(wrong)} {'thing' if len(wrong) == 1 else 'things'} to fix first.")
            for w in wrong:
                print(f"  - {w}")
            return 1
        store.propose(draft.id, proposals)
        print(f"Proposed {_count(len(proposals), 'tree', 'trees')} for “{draft.title}” ({draft.id}): "
              + "; ".join(f"{'ABCD'[i]} {p['name']} ({shape(as_draft(p, draft))})" for i, p in enumerate(proposals)))
        print("The family picks one on the studio (and can change it there); then write the story from it.")
        return 0
    if not drafts:
        print("No ideas. Start one on https://tale-time-studio.web.app (+ Nueva idea).")
    written = written_from(stories)
    for d in drafts:
        print(summary(d, written))
    return 0
