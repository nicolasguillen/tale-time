// A page of a story's tree grows out of its box into the card open over the tree, and shrinks back into it when it
// closes: the card is drawn where it ends, then moved and scaled from the box (or to it). Its contents fade, so the
// scaled words are never seen. Nothing moves with "reduce motion".
const EASE = "cubic-bezier(0.2, 0.8, 0.2, 1)";

const still = () => window.matchMedia("(prefers-reduced-motion: reduce)").matches;

function asBox(card, box) {
  const a = box.getBoundingClientRect();
  const b = card.getBoundingClientRect();
  return {
    transform: `translate(${a.left - b.left}px, ${a.top - b.top}px) scale(${a.width / b.width}, ${a.height / b.height})`,
    backgroundColor: getComputedStyle(box).backgroundColor,
  };
}

export function grow(layer, card, box) {
  if (still() || !box) return;
  const ms = 320;
  card.animate([asBox(card, box), { transform: "none", backgroundColor: getComputedStyle(card).backgroundColor }], { duration: ms, easing: EASE });
  for (const el of card.children) el.animate([{ opacity: 0 }, { opacity: 0, offset: 0.4 }, { opacity: 1 }], { duration: ms });
  layer.querySelector(".xbackdrop")?.animate([{ opacity: 0 }, { opacity: 1 }], { duration: ms });
}

// Resolves once the card is back in its box (at once with "reduce motion").
export async function shrink(layer, card, box) {
  if (still() || !box) return;
  const ms = 260;
  const opts = { duration: ms, easing: EASE, fill: "forwards" };
  const moves = [
    card.animate([{ transform: "none", backgroundColor: getComputedStyle(card).backgroundColor }, asBox(card, box)], opts),
    ...[...card.children].map((el) => el.animate([{ opacity: 1 }, { opacity: 0, offset: 0.45 }, { opacity: 0 }], opts)),
    layer.querySelector(".xbackdrop")?.animate([{ opacity: 1 }, { opacity: 0 }], opts),
  ].filter(Boolean);
  await Promise.all(moves.map((m) => m.finished.catch(() => {})));
}

// Another page in the open card: its contents come in softly.
export function swap(card) {
  if (still()) return;
  for (const el of card.children) el.animate([{ opacity: 0.25 }, { opacity: 1 }], { duration: 180, easing: "ease-out" });
}
