# Read a Setlist in one strip of several Sheets

ADR 0003 made the viewer one zoomable strip of the **Pages** of one **Sheet**. Reading a
**Setlist**, the musician moves from Sheet to Sheet mid-performance. A swipe in portrait has to carry
on past a Sheet's edge into the next entry's Sheet in the same gesture. In landscape, the whole
Setlist has to read as one strip, with a small gap between Sheets, that scrolls and pans across them
even while zoomed. A strip that holds one Sheet can't do that: moving to the next entry meant
replacing it, which ends any gesture in progress and resets the zoom.

So the reader shows a Setlist in **one strip of several Sheets**, SAGE's `DocumentStrip`, one
document per readable **Setlist entry**, in running order, keyed by the entry, so a repeated **Song**
has a place of its own each time. The strip owns the rules for crossing from one Sheet to the next,
as it owns where a **Turn** lands. Turns, paging swipes and free scrolling cross Sheets the same way
they cross Pages, and stop at the Setlist's ends. Zoomed in portrait, a pan stays inside the
Sheet of the **Focused page**. Zoomed in landscape, it crosses the whole strip. The strip opens
Sheets itself, and only a window of them: the Focused page's Sheet, its neighbours, any on screen,
and the two that left the window last. So memory follows the window, not the Setlist's length. The
Focused page is kept by its entry, so it survives a rotation, a resize and changes to the list. The
reader follows the strip's focus for its title and play history. It doesn't move the strip itself.

A Sheet opened on its own still shows in a one-Sheet `PageStrip`, as ADR 0003 describes.

## Considered Options

- **A strip per entry, replaced at each Sheet's end.** Kept the single-Sheet strip, but the new
  strip starts a new gesture and zoom, so a swipe can't cross an edge, and landscape can't show two
  Sheets at once.
- **One strip over every Page of the Setlist, all Sheets open.** Simple geometry, but memory and
  open files grow with the Setlist's length.

## Consequences

- Pages of different Sheets may differ in aspect, so the one-aspect assumption of ADR 0003 holds per
  Sheet, not per strip. Until a Sheet opens, its place is sized from the catalog's Page count and
  letter size, and it re-lays out around the Focused page when it opens.
- A Sheet that can't be opened shows its error, with Retry and Skip, in its place in the strip.
  Skipping removes it from the list, and the strip focuses the next entry it can open (or the
  previous one when there's none). The reader can't choose where the strip lands, so a Skip lands
  where the strip's rule says, not by the direction the musician was reading in.
- A paging Turn is the strip's own, so two quick key presses at a Sheet's end Turn twice, as they do
  inside a Sheet.
- `PdfConfigById` names no part, so a change of part opens every Sheet in the window again.
- A kept Sheet read from its older copy (ADR 0004) keeps those Pages while it may be on screen. When
  its update lands, the reader opens the update in its place only once the Sheet is off screen: in
  portrait, two entries or more from the Focused page's; in landscape, also beyond the Pages the
  viewport holds from it. The strip doesn't say what it shows, so the reader bounds it from the
  Focused page and the catalog's Page counts.
