"""`story drafts`: the stories drafted on Tale Time Studio, the family's private website (docs/studio.md, "Drafts").

On the website, "+ Nueva historia" starts a draft: a title, the idea, a category, a character, and the story's tree of
pages built by hand (a page goes on to another, a choice's two cards lead to two pages, an ending ends a path). Drafts
live in Firestore (`drafts`) and are never published. This command reads them, so a story can start in the pipeline
from one (the /new-story skill, "From a studio draft"):

    uv run story drafts                  list them, the last changed first
    uv run story drafts show <draft>     one draft as Markdown: the idea, every page in reading order, what isn't finished

`<draft>` is a draft's code (at the bottom of its page on the website; its first characters are enough) or its title.
Only names are printed, never an email: what's printed may end up in the repo, which is public.
"""
from dataclasses import dataclass, field

from . import firestore

COLLECTION = "drafts"
CATEGORIES = {"intro": "Intro (free, inside the app)", "2-3": "Principiante (2–3)", "4-5": "Avanzado (4–5)",
              "6-8": "Muy avanzado (6–8)"}


@dataclass
class Draft:
    id: str
    title: str = ""
    idea: str = ""
    category: str = ""
    character: str = ""
    lang: str = "es"
    start: str = ""
    nodes: dict = field(default_factory=dict)
    by: str = ""  # the name of who started it
    edited_by: str = ""  # the name of who changed it last
    created: str = ""
    updated: str = ""


def from_document(doc: dict) -> Draft:
    d = firestore.fields(doc)
    return Draft(id=d["id"], title=d.get("title") or "", idea=d.get("idea") or "", category=d.get("category") or "",
                 character=d.get("character") or "", lang=d.get("lang") or "es", start=d.get("start") or "",
                 nodes=d.get("nodes") or {}, by=d.get("authorName") or "", edited_by=d.get("updatedByName") or "",
                 created=d.get("created") or "", updated=d.get("updated") or "")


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


def summary(draft: Draft) -> str:
    loose = len(loose_ends(draft)) + len(unreached(draft))
    bits = [CATEGORIES.get(draft.category, draft.category or "no category"), f"character: {_character(draft)}",
            shape(draft) + (f", {_count(loose, 'thing', 'things')} not finished" if loose else "")]
    changed = " ".join(filter(None, [_day(draft.updated), f"by {draft.edited_by}" if draft.edited_by else ""]))
    return f"{draft.id}  {draft.title or '(untitled)'}\n    " + " · ".join(bits) + (f"\n    changed {changed}" if changed else "")


def markdown(draft: Draft) -> str:
    lines = [f"# {draft.title or '(untitled)'}", "",
             f"Draft `{draft.id}` on Tale Time Studio (never published) · category: "
             f"{CATEGORIES.get(draft.category, draft.category or 'none')} · character: {_character(draft)} · "
             f"language: {draft.lang}"]
    made = [f"started{f' by {draft.by}' if draft.by else ''} on {_day(draft.created)}" if draft.created else "",
            f"last changed{f' by {draft.edited_by}' if draft.edited_by else ''} on {_day(draft.updated)}"
            if draft.updated else ""]
    if any(made):
        said = "; ".join(filter(None, made))
        lines.append(said[0].upper() + said[1:])
    lines += ["", "## The idea", "", draft.idea.strip() or "(none written)", "", "## The tree", "", shape(draft) + "."]
    for nid in reading_order(draft):
        node = draft.nodes[nid]
        kind = _kind(node)
        head = f"### {nid} · {kind}"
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
    unfinished = loose_ends(draft) + [f"{n} isn't reached from the first page" for n in unreached(draft)]
    if unfinished:
        lines += ["", "## Not finished", ""] + [f"- {u}." for u in unfinished]
    return "\n".join(lines) + "\n"


# The command ------------------------------------------------------------------------------------------------------------

class Firestore(firestore.Firestore):
    """The `drafts` collection."""

    def drafts(self) -> list[Draft]:
        found = [from_document(doc) for doc in self.query(COLLECTION)]
        return sorted(found, key=lambda d: d.updated, reverse=True)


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


def run(action: str, key: str = "", store: Firestore | None = None) -> int:
    store = store or Firestore()
    drafts = store.drafts()
    if action == "show":
        if not key:
            raise SystemExit("Name the draft: `uv run story drafts show <code or title>`")
        print(markdown(find(drafts, key)), end="")
        return 0
    if not drafts:
        print("No drafts. Start one on https://tale-time-studio.web.app (+ Nueva historia).")
    for d in drafts:
        print(summary(d))
    return 0
