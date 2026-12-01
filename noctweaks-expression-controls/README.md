# Piano Roll: Expression Controls

Part of **NocTweaks** by noctaur. Note expression tools for the piano roll.

**[Download the latest release](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-expression-controls-0.3.0)** (0.3.0), then add the zip in Patchbay with *Add Mod…*.

**New in 0.3.0:** copy a shape and paste it onto other notes' expressions, not just automation (from the
right-click menu or the Inspector, on several notes at once, stopping at each note's end), and copy shapes
from automation too. See [What it adds](#what-it-adds) below.

![Expression Controls](images/top.png)

## How to use it: it all works on nodes

Almost everything here works on **expression nodes** (the points on a note's expression curve), not on notes.
Selecting a note isn't enough; the tools only show up once nodes are selected.

1. Open a note's expression (Pitch/Transpose, Pressure, Timbre, Gain or Pan) in the piano roll.
2. **Select nodes:** click one node, or drag a box around several.
3. The **Points Inspector** then shows the *Expression Shape* section, and right-clicking a selected node shows
   the shape and copy items.

What gets changed depends on the nodes you select:

- **Several nodes:** the stretch from the first selected node to the last.
- **One node:** from that node to the next node (or to the end of the note if it's the last).

To paste a copied shape, the same applies: select a **node** first (an expression node on a note, or an
automation node), and the shape starts there.

## What it adds

- **Expression Shape** section in the Points Inspector (with nodes selected): pick a shape
  (sine, triangle, saw up/down, square, ramps, random, flat) and draw it over the selected expression
  points, with Cycles, Amount, Skew, Grow/Fade, In/Out, live **Melt** and **Simplify**: redraws the selection with
  far fewer points that keep its shape, the way you'd draw it by hand with Alt-curved segments (a point on
  each peak and trough and one between them, each segment bent to fit). Higher amounts let go of small wiggles. Every change is one undo step.

  ![Simplify keeping the shape with fewer points](images/exp-simplify.gif)

  ![Drawing a shape over expression points and changing its cycles](images/exp-shapes.gif)

- **Copy and paste shapes between nodes:** select expression points and click *Copy Shape* in the Inspector
  (or right-click › *Copy Shape*); two or more automation points can be copied from their right-click menu too.
  Then paste it anywhere there are nodes:
  - **onto a note's expression** (the same expression or another, on the same note or others): select a node
    and click *Paste Shape* in the Inspector, or right-click › *Paste Shape*. With nodes on several notes
    selected, each of those notes gets it. The shape stops at the end of the note.
  - **onto automation**, in a clip or in the arranger: select an automation node; its Points Inspector has a
    *Shape* section with *Paste Shape*, and its right-click menu has *Paste Shape* too.

  **Depth** sets how far the pasted shape swings: *As Copied*, or a share of the target's range (5 % steps in
  the Inspector, fixed depths in the menu). The shape starts at the node's time and level, curved segments
  included.

  ![Copying an expression shape and pasting it onto automation](images/exp-copy-paste.gif)

- Shape items in the note editor's right-click menu and in the menu for selected notes and points.
- **Ctrl+drag copies expression points**, like notes: the originals stay put, a preview of the copy follows
  the mouse, and on release the copied shape is written where you drop it, smoothed into the points around it.
- The note editor opens on the **piano roll** instead of the drum grid on tracks with a drum machine
  (picking the drum grid by hand still works).

## Notes

- Built against Bitwig 6.1.4, Patchbay's reference version, so Patchbay can run it on every Bitwig version it
  supports (6.0 to 6.1.7) on Windows, macOS and Linux. So far it has only been tested on Windows with 6.1.7.
- The edit modes strip that used to be part of this mod is now its own mod:
  [Edit Modes Strip](../noctweaks-edit-modes).
- The shape icons are the mod's own SVGs (in `icons/`).
- Not affiliated with Bitwig: an unofficial community project, not made, endorsed or supported by Bitwig GmbH.
