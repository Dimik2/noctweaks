package io.github.noctaur.trackpresets;

import bitwig.obf.Fq;    // Bitwig's UI thread
import bitwig.obf.Opy;   // a parameter with a value (a send's level)
import bitwig.obf.aL;    // a parameter's range
import bitwig.obf.euX;   // a send
import bitwig.obf.xJo;   // a channel: a track's mixer, devices and sends (an FX track is one)
import com.bitwig.flt.document.core.master.SC;    // a list of tracks: the project or a group
import com.bitwig.flt.document.core.master.TL;    // what a send goes to
import com.bitwig.flt.document.core.master.g2L;   // a project
import com.bitwig.flt.document.core.master.ruS;   // a project's (or group's) track list
import com.bitwig.flt.document.core.master.zwV;   // a track

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Sends to FX tracks, carried with track presets.
 *
 * Saving: the FX tracks the saved tracks send to (with a level above off) go into the preset too, and so do the
 * FX tracks those send to, and so on. Loading: they're always added as new FX tracks, at the end of the FX tracks,
 * never matched to or changing ones already in the project; the loaded tracks' sends to them get the saved levels,
 * on/off and pre/post.
 *
 * Bitwig's model (from its DAWproject exporter and importer): a project's FX tracks are their own list
 * (SC.zpW()/Lcd(i), channels); every channel has one send per FX track (xJo.TbN().iW2()), each with a target
 * (QNk().JJY()), a level (jhH(), a parameter), on/off (hUR()/cfM(boolean)) and pre/post (jFL()/FzB(fO)). Tracks
 * of either kind are pasted across projects through Bitwig's track clipboard (ruS.cfM(List, ...) for tracks,
 * ruS.MRY(List, ...) for FX tracks), which makes new sends with Bitwig's defaults, so the levels are set after.
 */
final class SendFx {
   private SendFx() {
   }

   // ------------------------------------------------------------------ the model

   /** A track's channel (its mixer and sends); an FX track is its own. */
   static xJo channel(Object track) {
      try {
         if (track instanceof xJo x) {
            return x;
         }
         if (track instanceof zwV z) {
            return z.JJY();
         }
      } catch (Throwable ignored) {
      }
      return null;
   }

   /** A list's tracks (a group's children, or a project's top level). */
   static List<zwV> tracks(SC list) {
      List<zwV> out = new ArrayList<>();
      if (list != null) {
         for (int i = 0, n = list.ugU(); i < n; i++) {
            zwV t = list.dvk(i);
            if (t != null) {
               out.add(t);
            }
         }
      }
      return out;
   }

   /** The tracks and every track inside them (groups opened), in order. */
   static List<Object> walk(List<?> tops) {
      List<Object> out = new ArrayList<>();
      for (Object t : tops) {
         walk(t, out);
      }
      return out;
   }

   private static void walk(Object t, List<Object> out) {
      out.add(t);
      if (t instanceof SC group) {
         for (zwV c : tracks(group)) {
            walk(c, out);
         }
      }
   }

   static List<xJo> channels(List<Object> tracks) {
      List<xJo> out = new ArrayList<>();
      for (Object t : tracks) {
         out.add(channel(t));   // null kept, so the lists stay paired
      }
      return out;
   }

   /** A project's FX tracks, in order. */
   static List<xJo> fxTracks(SC root) {
      List<xJo> out = new ArrayList<>();
      if (root != null) {
         for (int i = 0, n = root.zpW(); i < n; i++) {
            out.add(root.Lcd(i));
         }
      }
      return out;
   }

   @SuppressWarnings("unchecked")
   static List<euX> sends(xJo ch) {
      try {
         List<euX> s = ch == null ? null : (List<euX>) (List<?>) ch.TbN().iW2();
         return s == null ? List.of() : new ArrayList<>(s);
      } catch (Throwable t) {
         return List.of();
      }
   }

   static xJo target(euX send) {
      try {
         TL to = send.QNk();
         return to == null ? null : to.JJY();
      } catch (Throwable t) {
         return null;
      }
   }

   static double level(euX send) {
      return ((Opy) (Object) send.jhH()).hUR();
   }

   /** The send is turned up (above the bottom of its range). */
   static boolean active(euX send) {
      try {
         Opy p = (Opy) (Object) send.jhH();
         double v = p.hUR();
         try {
            aL r = p.jHi();
            double min = Math.min(r.wGc(), r.qoU()), max = Math.max(r.wGc(), r.qoU());
            return v > min + 1e-6 * Math.max(1e-9, max - min);
         } catch (Throwable t) {
            return v > 1e-9;
         }
      } catch (Throwable t) {
         return false;
      }
   }

   /**
    * The FX tracks these channels send to (turned up), and the FX tracks those send to, and so on: in the
    * project's FX order.
    */
   static List<xJo> needed(List<xJo> channels, SC root) {
      List<xJo> all = fxTracks(root);
      Set<xJo> found = Collections.newSetFromMap(new IdentityHashMap<>());
      List<xJo> queue = new ArrayList<>();
      for (xJo c : channels) {
         if (c != null) {
            queue.add(c);
         }
      }
      for (int i = 0; i < queue.size(); i++) {
         for (euX s : sends(queue.get(i))) {
            xJo to = target(s);
            if (to != null && active(s) && contains(all, to) && found.add(to)) {
               queue.add(to);
            }
         }
      }
      List<xJo> out = new ArrayList<>();
      for (xJo fx : all) {
         if (found.contains(fx)) {
            out.add(fx);
         }
      }
      return out;
   }

   private static boolean contains(List<xJo> list, xJo x) {
      for (xJo o : list) {
         if (o == x) {
            return true;
         }
      }
      return false;
   }

   /**
    * Gives each channel in `to` the sends of the channel at the same place in `from`, for the sends that go to
    * an FX track in fxFrom: the matching send in `to` is the one to the FX track at the same place in fxTo.
    * Returns how many sends were set.
    */
   static int copySends(List<xJo> from, List<xJo> to, List<xJo> fxFrom, List<xJo> fxTo) {
      int set = 0;
      for (int i = 0; i < Math.min(from.size(), to.size()); i++) {
         xJo a = from.get(i), b = to.get(i);
         if (a == null || b == null) {
            continue;
         }
         List<euX> bs = sends(b);
         for (euX s : sends(a)) {
            int k = indexOf(fxFrom, target(s));
            if (k < 0 || k >= fxTo.size()) {
               continue;
            }
            xJo dest = fxTo.get(k);
            for (euX d : bs) {
               if (target(d) == dest) {
                  try {
                     ((Opy) (Object) d.jhH()).iHb(level(s));
                     if (d.hUR() != s.hUR()) {
                        d.cfM(s.hUR());          // on/off
                     }
                     if (s.jFL() != null && !s.jFL().equals(d.jFL())) {
                        d.FzB(s.jFL());          // pre/post
                     }
                     set++;
                  } catch (Throwable t) {
                     TrackPresets.log("Track presets: could not set a send", t);
                  }
                  break;
               }
            }
         }
      }
      return set;
   }

   private static int indexOf(List<xJo> list, xJo x) {
      for (int i = 0; i < list.size(); i++) {
         if (list.get(i) == x) {
            return i;
         }
      }
      return -1;
   }

   // ------------------------------------------------------------------ waiting for Bitwig

   /**
    * Runs `then` on the UI thread once `ready` is true (checked there every 100 ms, for up to `ms`), or `late`
    * if it never is. Pasting tracks can finish after the call returns (plug-in states come from the audio engine).
    */
   static void when(BooleanSupplier ready, Runnable then, Runnable late, long ms) {
      long until = System.currentTimeMillis() + ms;
      Runnable[] check = new Runnable[1];
      check[0] = () -> {
         boolean ok;
         try {
            ok = ready.getAsBoolean();
         } catch (Throwable t) {
            ok = false;
         }
         if (ok) {
            run(then);
         } else if (System.currentTimeMillis() > until) {
            run(late);
         } else {
            later(check[0], 100);
         }
      };
      later(check[0], 50);
   }

   private static final java.util.Timer TIMER = new java.util.Timer("Track presets: sends", true);

   static void later(Runnable r, long ms) {
      TIMER.schedule(new java.util.TimerTask() {
         @Override
         public void run() {
            Fq.cfM(r);   // on Bitwig's UI thread
         }
      }, ms);
   }

   private static void run(Runnable r) {
      if (r == null) {
         return;
      }
      try {
         r.run();
      } catch (Throwable t) {
         TrackPresets.log("Track presets: sends", t);
      }
   }

   // ------------------------------------------------------------------ adding a preset's FX tracks

   /** Identities of a list's tracks now, to find the new ones after a paste. */
   static Set<Object> snapshot(List<?> items) {
      Set<Object> s = Collections.newSetFromMap(new IdentityHashMap<>());
      s.addAll(items);
      return s;
   }

   static <T> List<T> added(List<T> now, Set<Object> before) {
      List<T> out = new ArrayList<>();
      for (T t : now) {
         if (!before.contains(t)) {
            out.add(t);
         }
      }
      return out;
   }

   /**
    * After a preset's tracks (presetTops, from the preset project) went into `into` as new tracks (found by
    * comparing with `before`): adds the FX tracks they send to as new FX tracks of `into`'s project and sets their
    * sends. `into` is the list the tracks went in (the project, or a group); FX tracks always go in the project.
    */
   static void bring(List<?> presetTops, g2L preset, SC into, Set<Object> before, String what) {
      SC presetRoot = preset == null ? null : preset.spd();
      if (presetRoot == null || presetRoot.zpW() == 0) {
         return;   // no FX tracks in the preset (or a preset saved before they were)
      }
      List<xJo> presetChannels = channels(walk(presetTops));
      List<xJo> fx = needed(presetChannels, presetRoot);
      if (fx.isEmpty()) {
         return;
      }
      when(() -> added(tracks(into), before).size() >= presetTops.size(), () -> {
         List<zwV> newTops = added(tracks(into), before);
         // Bitwig can run a drop's insert step twice for one drop: the tracks that arrived get their FX tracks once
         synchronized (HANDLED) {
            for (zwV t : newTops) {
               if (HANDLED.contains(t)) {
                  TrackPresets.log("Track presets: " + what + ": FX tracks already added for these tracks", null);
                  return;
               }
            }
            HANDLED.addAll(newTops);
         }
         g2L dst = document(into);
         ruS root = dst == null ? null : dst.spd();
         if (root == null) {
            TrackPresets.log("Track presets: " + what + ": no project to add FX tracks to", null);
            return;
         }
         Set<Object> fxBefore = snapshot(fxTracks(root));
         root.MRY(new ArrayList<Object>(fx), root.zpW(), true, null);   // new FX tracks, after the others
         when(() -> added(fxTracks(root), fxBefore).size() >= fx.size(), () -> {
            List<xJo> newFx = added(fxTracks(root), fxBefore);
            List<xJo> from = new ArrayList<>(presetChannels);
            from.addAll(fx);
            List<xJo> to = channels(walk(newTops));
            to.addAll(newFx);
            if (to.size() != from.size()) {
               TrackPresets.log("Track presets: " + what + ": " + from.size() + " channels in the preset, "
                  + to.size() + " added; sends matched in order", null);
            }
            int n = copySends(from, to, fx, newFx);
            TrackPresets.log("Track presets: " + what + ": added " + newFx.size() + " FX track(s), set " + n + " send(s)", null);
         }, () -> TrackPresets.log("Track presets: " + what + ": the FX tracks didn't arrive", null), 5000);
      }, () -> TrackPresets.log("Track presets: " + what + ": the tracks didn't arrive, FX tracks not added", null), 8000);
   }

   /** Tracks that already got their preset's FX tracks (weak: they go when the project does). */
   private static final Set<Object> HANDLED = Collections.newSetFromMap(new java.util.WeakHashMap<>());

   static g2L document(SC list) {
      try {
         Object d = list.apV();
         return d instanceof g2L g ? g : null;
      } catch (Throwable t) {
         return null;
      }
   }
}
