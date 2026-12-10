"""Size budgets per category (plan.md §4), keyed by its ages: Principiante 2-3, Avanzado 4-5, Muy avanzado 6-8, plus
the intro stories' own band. The first plan's bands (3-5, 4-7, 7-10) were retired on 2026-12-05. Ranges are inclusive. "Pages" counts every node: pages, forks, endings.

A category follows the length (the user, 2026-12-08): `story check` fails a story over a range, and only warns under one."""
from dataclasses import dataclass


@dataclass(frozen=True)
class Budget:
    words_per_page: tuple[int, int]
    pages_per_playthrough: tuple[int, int]
    forks_per_playthrough: tuple[int, int]
    pages_total: tuple[int, int]
    endings: tuple[int, int]
    max_images: int


INTRO_BAND = "2-5"  # the intro stories: one per recurring character, free and in the app (plan.md §5)

BANDS: dict[str, Budget] = {
    INTRO_BAND: Budget((10, 45), (4, 7), (1, 1), (5, 9), (2, 2), 12),
    "2-3": Budget((5, 45), (5, 7), (1, 2), (8, 12), (2, 2), 20),  # Principiante
    "4-5": Budget((20, 50), (6, 10), (2, 3), (10, 20), (3, 4), 35),  # Avanzado
    "6-8": Budget((50, 100), (8, 14), (3, 5), (18, 28), (4, 6), 50),  # Muy avanzado
}
