package io.github.noctaur.expression;

import bitwig.obf.*;

import java.util.ArrayList;
import java.util.List;

/**
 * Copy a shape (from note expression points or automation points), paste it onto either.
 *
 * Copy takes the stretch of the selected points (first selected point to last; one expression point: to the
 * next one), as its points, values and curved segments. Paste writes it from a selected point, at its time and
 * level: onto an automation lane (in a clip or the arranger), or onto a note's expression (on each note with a
 * selected point, cut off at the note's end). The depth sets how far it moves: as copied (the same share of the
 * range), or scaled so its swing is 10, 25, 50 or 100 % of the target's range.
 */
final class NocPaste {
   private NocPaste() {
   }

   /** The copied shape: times from its start (beats), normalized values, curvature of the segment after each. */
   private static volatile double[] ct, cv, cc;
   private static volatile String copiedFrom;

   static final Depth[] DEPTHS = Depth.values();

   enum Depth {
      AS_COPIED("As Copied", Double.NaN),
      TEN("10 %", 0.10),
      QUARTER("25 %", 0.25),
      HALF("50 %", 0.50),
      FULL("Full Range", 1.0);

      final String label;
      final double swing;

      Depth(String label, double swing) {
         this.label = label;
         this.swing = swing;
      }
   }

   static boolean has() {
      return ct != null && ct.length >= 2;
   }

   static String describe() {
      if (!has()) {
         return "Nothing copied yet";
      }
      double len = ct[ct.length - 1];
      return "Copied: " + copiedFrom + ", " + ct.length + " points over " + beats(len);
   }

   private static String beats(double b) {
      return (Math.abs(b - Math.rint(b)) < 1e-6 ? String.valueOf((long)Math.rint(b)) : String.format(java.util.Locale.ROOT, "%.2f", b))
         + (Math.abs(b - 1) < 1e-6 ? " beat" : " beats");
   }

   // ------------------------------------------------------------------ copy

   /** Copies the stretch of these expression points (the first note's, if several notes are selected). */
   static boolean copy(List<Object> items, hJh expression, ucd parameter) {
      try {
         java.util.Map<dpB, List<hMP>> picked = NocShapes.byNote(items);
         if (picked.isEmpty()) {
            NocShapePanel.status("Select expression points to copy");
            return false;
         }
         // Every selected point, in time order. (Grouping them by note split one curve into pieces, so they
         // are all taken; with several notes selected, the one with the most points.)
         java.util.Set<hMP> all = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
         int kinds = 0;
         for (Object o : NocShapes.unwrap(items)) {
            if (o instanceof hMP p) {
               all.add(p);
            } else {
               kinds++;
            }
         }
         List<hMP> pts = new ArrayList<>(all);
         if (picked.size() > 1) {
            List<hMP> best = null;
            for (List<hMP> g : picked.values()) {
               if (best == null || g.size() > best.size()) {
                  best = g;
               }
            }
            if (best != null && best.size() * 2 > pts.size()) {
               pts = new ArrayList<>(best);
            }
         }
         pts.sort(java.util.Comparator.comparingDouble(NocShapes::time));
         Expr.log("Copy: " + all.size() + " point(s) selected (" + picked.size() + " note group(s), " + kinds
            + " other item(s)); copying " + pts.size(), null);
         double[] range = NocShapes.mapping(parameter);
         double[] t, v, c;
         if (pts.size() >= 2) {
            int n = pts.size();
            t = new double[n];
            v = new double[n];
            c = new double[n];
            for (int i = 0; i < n; i++) {
               hMP p = pts.get(i);
               t[i] = NocShapes.time(p);
               v[i] = NocShapes.normalized(p.tp2(), range);  // the point's value, 0..1 of the expression's range
               c[i] = i < n - 1 ? p.dS_() : 0;               // the curvature of the segment after it
            }
         } else {
            // One point: from it to the next point (or the note's end).
            List<NocShapes.Span> spans = NocShapes.readSpans(picked, parameter);
            if (spans.isEmpty()) {
               NocShapePanel.status("Nothing after the selected point to copy");
               return false;
            }
            double[][] q = NocShapes.structure(spans.get(0), 0);
            t = q[0];
            v = q[1];
            c = q[2];
         }
         if (t.length < 2) {
            NocShapePanel.status("Select at least two points to copy");
            return false;
         }
         double t0 = t[0];
         double[] rt = new double[t.length];
         for (int i = 0; i < t.length; i++) {
            rt[i] = t[i] - t0;
         }
         ct = rt;
         cv = v.clone();
         cc = c.clone();
         copiedFrom = expression == null ? "expression" : NocShapes.titleOf(expression);
         NocShapePanel.status(describe());
         Expr.log("Paste: copied " + t.length + " points over " + rt[rt.length - 1] + " beats from " + copiedFrom, null);
         return true;
      } catch (Throwable t) {
         Expr.log("Paste: copy failed", t);
         NocShapePanel.status("Couldn't copy the shape");
         return false;
      }
   }

   /** Copies the stretch of these automation points (first to last; two at least). */
   static boolean copyAutomation(List<hMP> points) {
      try {
         List<hMP> pts = new ArrayList<>(points);
         pts.sort(java.util.Comparator.comparingDouble(NocShapes::time));
         if (pts.size() < 2) {
            NocShapePanel.status("Select at least two automation points to copy");
            return false;
         }
         int n = pts.size();
         double[] t = new double[n], v = new double[n], c = new double[n];
         double t0 = NocShapes.time(pts.get(0));
         for (int i = 0; i < n; i++) {
            hMP p = pts.get(i);
            t[i] = NocShapes.time(p) - t0;
            v[i] = level(p);
            double k = 0;
            try {
               k = i < n - 1 ? p.dS_() : 0;
            } catch (Throwable ignored) {
            }
            c[i] = k;
         }
         ct = t;
         cv = v;
         cc = c;
         copiedFrom = "automation";
         NocShapePanel.status(describe());
         Expr.log("Paste: copied " + n + " automation points over " + t[n - 1] + " beats (" + pts.get(0).getClass().getName() + ")", null);
         return true;
      } catch (Throwable t) {
         Expr.log("Paste: copying automation failed", t);
         NocShapePanel.status("Couldn't copy the shape");
         return false;
      }
   }

   /** An automation point's value as 0..1 of its parameter's range. */
   private static double level(hMP p) {
      double raw = p.tp2();
      try {
         bma lane = p.emh();
         if (lane != null) {
            return Math.max(0, Math.min(1, lane.bS_().cfM((dfo) p)));
         }
      } catch (Throwable ignored) {
      }
      return Math.max(0, Math.min(1, raw));
   }

   // ------------------------------------------------------------------ paste

   /** The selected automation points (points not on a note). */
   static List<hMP> automationPoints(List<Object> items) {
      List<hMP> out = new ArrayList<>();
      for (Object o : NocShapes.unwrap(items)) {
         if (o instanceof hMP p && NocShapes.noteOf(p) == null) {
            out.add(p);
         }
      }
      return out;
   }

   /** Pastes at a depth in percent (0 = as copied). */
   static void paste(List<hMP> points, int percent) {
      if (percent <= 0) {
         paste(points, Depth.AS_COPIED);
      } else {
         paste(points, percent + " %", percent / 100.0);
      }
   }

   /** Pastes the copied shape from the earliest of these automation points, at this depth. */
   static void paste(List<hMP> points, Depth depth) {
      paste(points, depth.label, depth.swing);
   }

   static void paste(List<hMP> points, String label, double depthSwing) {
      try {
         if (!has()) {
            NocShapePanel.status("Copy a shape first");
            return;
         }
         if (points.isEmpty()) {
            NocShapePanel.status("Select an automation point to paste from");
            return;
         }
         hMP anchor = points.get(0);
         for (hMP p : points) {
            if (NocShapes.time(p) < NocShapes.time(anchor)) {
               anchor = p;
            }
         }
         bma lane = anchor.emh();        // the automation lane (its events) the point is on
         if (lane == null) {
            NocShapePanel.status("This point isn't on an automation lane");
            return;
         }
         vcm mapping = lane.bS_();       // how the lane maps values
         double raw = anchor.tp2();      // the point's value, in the parameter's own units (Hz, dB, …)
         double level;
         try {
            level = mapping.cfM((dfo) anchor);   // the same value as 0..1 of the parameter's range
         } catch (Throwable e) {
            level = Math.max(0, Math.min(1, raw));
         }
         level = Math.max(0, Math.min(1, level));
         double t0 = NocShapes.time(anchor);

         double[] st = ct, sv = cv, sc = cc;
         double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
         for (double x : sv) {
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
         }
         double swing = hi - lo;
         double scale = Double.isNaN(depthSwing) || swing < 1e-9 ? 1 : depthSwing / swing;
         int n = st.length;
         double[] t = new double[n], v = new double[n], c = sc.clone();
         for (int i = 0; i < n; i++) {
            t[i] = t0 + st[i];
            v[i] = Math.max(0, Math.min(1, level + (sv[i] - sv[0]) * scale));
         }
         final hMP from = anchor;
         NocShapes.undoable(lane, "Paste Expression Shape", new Object(), () ->
            lane.cfM(t, v, jRs.MRY, c, false, true, mapping, null)); // write the points (replaces that stretch)
         NocShapePanel.status("Pasted " + n + " points (" + label + ")");
         Expr.log("Paste: " + n + " points at " + t0 + " from level " + raw + " (" + label + ", scale " + scale
            + ") normalized " + level + " onto " + lane.getClass().getName() + " via " + from.getClass().getName(), null);
      } catch (Throwable t) {
         Expr.log("Paste: paste failed", t);
         NocShapePanel.status("Couldn't paste the shape");
      }
   }

   /** The selected expression points (points on notes). */
   static List<hMP> expressionPoints(List<Object> items) {
      List<hMP> out = new ArrayList<>();
      for (Object o : NocShapes.unwrap(items)) {
         if (o instanceof hMP p && NocShapes.noteOf(p) != null) {
            out.add(p);
         }
      }
      return out;
   }

   /**
    * Pastes the copied shape onto a note expression: on each note with selected points, from its earliest
    * selected point, at that point's level, cut off at the note's end.
    */
   static void pasteOnNotes(List<Object> items, bob editor, OjS selection, hJh expression, ucd parameter, String label, double depthSwing) {
      try {
         if (!has()) {
            NocShapePanel.status("Copy a shape first");
            return;
         }
         java.util.Map<dpB, List<hMP>> picked = NocShapes.byNote(NocShapes.unwrap(items));
         if (picked.isEmpty() || parameter == null) {
            NocShapePanel.status("Select an expression point to paste from");
            return;
         }
         double[] range = NocShapes.mapping(parameter);
         double[] st = ct, sv = cv, sc = cc;
         double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
         for (double x : sv) {
            lo = Math.min(lo, x);
            hi = Math.max(hi, x);
         }
         double swing = hi - lo;
         double scale = Double.isNaN(depthSwing) || swing < 1e-9 ? 1 : depthSwing / swing;
         kPd clip = null;
         try {
            clip = editor == null ? null : editor.mV_();
         } catch (Throwable ignored) {
         }
         try {
            if (editor != null) {
               editor.fJR().hQm();
            }
         } catch (Throwable ignored) {
         }
         final kPd editorClip = clip;
         int[] notes = {0}, points = {0};
         dpB first = picked.keySet().iterator().next();
         NocShapes.undoable(first, "Paste Expression Shape", new Object(), () -> {
            for (java.util.Map.Entry<dpB, List<hMP>> e : picked.entrySet()) {
               try {
                  dpB note = e.getKey();
                  hMP anchor = null;
                  for (hMP p : e.getValue()) {
                     if (anchor == null || NocShapes.time(p) < NocShapes.time(anchor)) {
                        anchor = p;
                     }
                  }
                  double t0 = NocShapes.time(anchor);
                  double level = Math.max(0, Math.min(1, NocShapes.normalized(anchor.tp2(), range)));
                  // Point times are either clip times or note-relative: the note's end in the same terms.
                  double len = ((iCu) note).nfq();
                  double start = note.NC();
                  double end = (t0 >= start - 1e-9 && t0 <= start + len + 1e-9) ? start + len : len;
                  List<double[]> out = new ArrayList<>();
                  for (int i = 0; i < st.length; i++) {
                     double t = t0 + st[i];
                     double v = level + (sv[i] - sv[0]) * scale;
                     if (t > end + 1e-9) {
                        if (i > 0) {   // cut the segment that runs past the note's end
                           double[] prev = out.get(out.size() - 1);
                           double pt = t0 + st[i - 1], pv = level + (sv[i - 1] - sv[0]) * scale;
                           if (end > pt + 1e-9) {
                              out.add(new double[]{end, NocShapes.Span.segment(end, pt, t, pv, v, sc[i - 1]), 0});
                           } else {
                              prev[2] = 0;
                           }
                        }
                        break;
                     }
                     out.add(new double[]{t, v, i < st.length - 1 ? sc[i] : 0});
                  }
                  if (out.size() < 2) {
                     Expr.log("Paste: no room after the point on a note (" + t0 + ", note ends " + end + ")", null);
                     continue;
                  }
                  int n = out.size();
                  double[] t = new double[n], v = new double[n], c = new double[n];
                  for (int i = 0; i < n; i++) {
                     t[i] = out.get(i)[0];
                     v[i] = Math.max(0, Math.min(1, out.get(i)[1]));
                     c[i] = out.get(i)[2];
                  }
                  kPd owner = NocShapes.clipOf(note);
                  if (owner == null) {
                     owner = editorClip;
                  }
                  note.cfM(parameter, t, v, jRs.MRY, c, owner, false, true, 0.0, selection);
                  notes[0]++;
                  points[0] += n;
               } catch (Throwable t) {
                  Expr.log("Paste: a note failed", t);
               }
            }
         });
         String what = expression == null ? "expression" : NocShapes.titleOf(expression);
         NocShapePanel.status(notes[0] == 0 ? "No room to paste after the selected point"
            : "Pasted onto " + what + " on " + notes[0] + (notes[0] == 1 ? " note" : " notes") + " (" + label + ")");
         Expr.log("Paste: " + points[0] + " points onto " + what + " on " + notes[0] + " note(s) (" + label + ", scale " + scale + ")", null);
      } catch (Throwable t) {
         Expr.log("Paste: pasting onto notes failed", t);
         NocShapePanel.status("Couldn't paste the shape");
      }
   }

   static void pasteOnNotes(List<Object> items, bob editor, OjS selection, hJh expression, ucd parameter, int percent) {
      if (percent <= 0) {
         pasteOnNotes(items, editor, selection, expression, parameter, Depth.AS_COPIED.label, Depth.AS_COPIED.swing);
      } else {
         pasteOnNotes(items, editor, selection, expression, parameter, percent + " %", percent / 100.0);
      }
   }

   /** "Paste Shape" with its depths, for selected expression points, in the note editor's menu. */
   static void pasteOnNotesMenu(dKW menu, java.util.function.Supplier<List<Object>> items, bob editor, OjS selection, hJh expression, ucd parameter) {
      if (!has()) {
         menu.cfM("Paste Shape (copy one first)", () -> {
         });
         return;
      }
      dKW sub = menu.Hnt("Paste Shape");
      for (Depth d : DEPTHS) {
         sub.cfM(d.label, () -> pasteOnNotes(items.get(), editor, selection, expression, parameter, d.label, d.swing));
      }
   }

   /** "Paste Expression Shape" with its depths, in a right-click menu. */
   static void pasteMenu(dKW menu, List<hMP> points) {
      if (points.isEmpty()) {
         return;
      }
      menu.ELS();
      if (points.size() >= 2) {
         menu.cfM("Copy Shape", () -> copyAutomation(points));
      }
      if (!has()) {
         menu.cfM("Paste Shape (copy one first)", () -> {
         });
         return;
      }
      dKW sub = menu.Hnt("Paste Shape");
      for (Depth d : DEPTHS) {
         sub.cfM(d.label, () -> paste(points, d));
      }
   }
}
