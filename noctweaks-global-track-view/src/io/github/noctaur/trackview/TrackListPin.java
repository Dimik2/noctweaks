package io.github.noctaur.trackview;

import bitwig.obf.*;
import com.bitwig.flt.document.core.iface.RYd; // something in the project (a track is)
import com.bitwig.flt.document.core.iface.WSA; // a track
import com.bitwig.flt.document.core.master.ruS; // a group of tracks

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * The Track List panel's pin, and arming tracks from the list.
 *
 * <ul>
 * <li>A <b>pin</b> in the panel's header, beside its two view buttons. Pinned, clicking a track in the list
 *     doesn't select it, so the tracks being edited (layered) stay as they are. Edit Tracks still changes
 *     them.</li>
 * <li>An <b>arm</b> button on each track row that can be armed (Bitwig's own button, as in the mixer).</li>
 * <li><b>Arm</b>, <b>Solo</b> and <b>Mute</b> for the clicked track at the end of a row's right-click menu.</li>
 * <li>Clicking a <b>group</b> edits every track inside it, layered.</li>
 * </ul>
 */
final class TrackListPin {
   private TrackListPin() {
   }

   private static final String KEY = "track-list-pinned";

   // ------------------------------------------------------------------ the pin

   static boolean pinned() {
      try {
         return Boolean.parseBoolean(TrackLayers.MOD.settings().get(KEY, "false"));
      } catch (Throwable t) {
         return false;
      }
   }

   static void setPinned(boolean on) {
      try {
         TrackLayers.MOD.settings().put(KEY, Boolean.toString(on));
         TrackLayers.MOD.settings().flush();
      } catch (Throwable t) {
         TrackLayers.MOD.log("could not save the pin", t);
      }
      PIN.fire();
   }

   /** The pin as a value a toggle button shows and sets (observable, so the button follows it). */
   static final Pin PIN = new Pin();

   static final class Pin implements AQw {
      private final List<foz> listeners = new CopyOnWriteArrayList<>();

      void fire() {
         for (foz l : listeners) {
            try {
               l.eventOccurred(this);
            } catch (Throwable t) {
               TrackLayers.MOD.log("pin", t);
            }
         }
      }

      @Override
      public boolean getBoolValue() {
         return pinned();
      }

      @Override
      public void setBoolValue(boolean on) {
         if (on != pinned()) {
            setPinned(on);
         }
      }

      @Override
      public Object getValue() {
         return getBoolValue();
      }

      @Override
      public boolean isSettable() {
         return true;
      }

      @Override
      public void setValue(Object v) {
         if (v instanceof Boolean b) {
            setBoolValue(b);
         }
      }

      @Override
      public boolean isObservable() {
         return true;
      }

      @Override
      public void addListener(foz l) {
         if (l != null) {
            listeners.add(l);
         }
      }

      @Override
      public void removeListener(foz l) {
         listeners.remove(l);
      }
   }

   private static volatile boolean pinOff;

   /** The header's button row is finished: add the pin after the two view buttons. */
   static void addPin(dWb row, aZy panel) {
      if (pinOff || row == null) {
         return;
      }
      try {
         dAd pin = dAd.cfM(PIN);           // a toggle button showing and setting the pin
         pin.MRY(kn.cfM());                // as the view buttons beside it
         pin.a_(w3.cfM);
         pin.TMF("pin.svg");               // Bitwig's own pin icon
         pin.TtY(true);
         if (panel != null) {
            pin.cfM(panel.jl_().znC().cfM("Borderless"));
         }
         pin.E3(0.5f);
         row.HL(pin);
      } catch (Throwable t) {
         pinOff = true;
         TrackLayers.MOD.log("Track List pin switched off", t);
      }
   }

   /** A press in the Track List panel: pinned, a press on a track doesn't select it. */
   static Object press(Object gesture) {
      try {
         if (gesture instanceof aZB && pinned()) { // aZB: selecting (and dragging) tracks in the list
            return null;
         }
      } catch (Throwable t) {
         TrackLayers.MOD.log("pin", t);
      }
      return gesture;
   }

   // ------------------------------------------------------------------ clicking a group

   /**
    * A click in the Track List picked a track. A group on its own has nothing to show in the editor, so once
    * Bitwig has selected it, the group is swapped for every track inside it (groups inside opened up too):
    * they're all edited, layered. Shift or Ctrl clicks keep the other selected tracks.
    */
   static Object picked(Object track) {
      try {
         if (track instanceof ruS group && !pinned()) {
            expandSoon(group);
         }
      } catch (Throwable t) {
         TrackLayers.MOD.log("group click", t);
      }
      return track;
   }

   private static final java.util.Timer TIMER = new java.util.Timer("noctweaks-track-list", true);

   /** Bitwig selects on the click's press or release: look for the group in a selection for a moment. */
   private static void expandSoon(ruS group) {
      long until = System.currentTimeMillis() + 1500;
      TIMER.schedule(new java.util.TimerTask() {
         private volatile boolean done;

         @Override
         public void run() {
            if (done || System.currentTimeMillis() > until) {
               cancel();
               return;
            }
            Fq.cfM(() -> { // on Bitwig's UI thread
               if (!done && expand(group)) {
                  done = true;
               }
            });
         }
      }, 50, 100);
   }

   /** Swaps the group for its tracks in the selection that has it; false while no selection has it yet. */
   private static boolean expand(ruS group) {
      try {
         for (ICh view : TrackLayers.views()) {
            List<Object> sel = TrackLayers.selection(view);
            if (!sel.contains(group)) {
               continue;
            }
            List<Object> inside = new java.util.ArrayList<>();
            TrackLayers.collect(group, inside, 0);
            if (inside.isEmpty()) {
               return true; // an empty group: leave it selected
            }
            List<Object> out = new java.util.ArrayList<>();
            for (Object o : sel) {
               if (o == group) {
                  for (Object t : inside) {
                     if (!out.contains(t)) {
                        out.add(t);
                     }
                  }
               } else if (!out.contains(o)) {
                  out.add(o);
               }
            }
            TrackLayers.select(view, out);
            return true;
         }
      } catch (Throwable t) {
         TrackLayers.MOD.log("could not open up the group", t);
         return true;
      }
      return false;
   }

   // ------------------------------------------------------------------ arm buttons on the rows

   private static volatile boolean armOff;

   /** A track row's parts (colour and icon, name): add the track's arm button after the name. */
   static dve[] withArm(dve row, Object track, dve[] parts) {
      if (armOff || !(track instanceof iKU t) || row == null || parts == null) {
         return parts;
      }
      try {
         dAd arm = bEe.MRY(row, t, null);           // Bitwig's arm button for the track
         dns.cfM(arm.DQO(), buO.Hnt((RYd) t));      // shown only for tracks that can be armed
         dve[] out = new dve[parts.length + 1];
         System.arraycopy(parts, 0, out, 0, parts.length);
         out[parts.length] = arm;
         return out;
      } catch (Throwable e) {
         armOff = true;
         TrackLayers.MOD.log("arm buttons in the Track List switched off", e);
         return parts;
      }
   }

   // ------------------------------------------------------------------ the row menu

   private static volatile boolean menuOff;

   /** A right-click in the Track List panel: Arm, Solo and Mute for the clicked track. */
   static void rowMenu(dKW menu, Object hit) {
      if (menuOff || menu == null) {
         return;
      }
      try {
         if (!(hit instanceof bCa row)) { // a track row
            return;
         }
         WSA track = row.LGf();
         if (!(track instanceof iKU t)) {
            return;
         }
         try {
            if (buO.Hnt((RYd) t).getBoolValue()) {
               menu.cfM("Arm", t.LGf());               // the track's arm switch
            }
         } catch (Throwable ignored) {
         }
         menu.cfM("Solo", t.uva().tp2());              // its solo switch
         menu.cfM("Mute", t.uva().lYc().iCS());        // its mute switch
      } catch (Throwable e) {
         menuOff = true;
         TrackLayers.MOD.log("Track List row menu switched off", e);
      }
   }
}
