package io.github.noctaur.editmodes;

import bitwig.obf.*;
import com.bitwig.graphics.SYo;
/**
 * NocTweaks: the always-visible edit mode strip (see NocModes).
 *
 * Bitwig's own segmented option widget, plus on/off:
 * - a lit button is the mode that's on; nothing lit means edit mode is off;
 * - clicking an unlit button selects its mode and switches edit mode on;
 * - clicking the lit button switches edit mode off.
 *
 * On/off goes through the mode button's own click (xcy), the same path as clicking Bitwig's button.
 * The button's on/off is driven by its click action, not by its "is_selected" value: uWE(false) only
 * changes that value when it's settable, so the mode stayed on, and every later click on that button
 * took the "switch off" branch again and did nothing.
 */
public class NocModeStrip extends dBE {
   private dCm button;

   static NocModeStrip create(dCm button) {
      NocModeStrip s = new NocModeStrip();
      s.button = button;
      s.iHb(false);   // vertical
      s.H_();
      return s;
   }

   /**
    * The strip is painted: follow the mode button's state. The hidden button no longer paints, so the
    * highlight is kept in sync from here (a shortcut or Undo can change the mode too).
    */
   @Override
   public void cfM(SYo g) {
      if (button != null) {
         NocModes.syncHighlight(button, this);
      }
      super.cfM(g);
   }

   /** A button was clicked (Heb: the user picks a choice; iMb, which calls it, can't be overridden from Java). */
   @Override
   public void TtY(Object choice) {
      dCm n = button;
      if (n == null || choice == null) {
         super.TtY(choice);
         return;
      }
      try {
         if (n.wuu() && choice.equals(n.urM())) {
            // The lit mode was clicked: switch edit mode off, as clicking Bitwig's own button does.
            n.xcy();
            if (n.wuu()) {
               n.uWE(false);
            }
         } else {
            // Another mode (or any mode while off): select it, then make sure edit mode is on.
            super.TtY(choice);
            if (!choice.equals(n.urM())) {
               n.tp2(choice);   // the mode button's own "select this choice"
            }
            if (!n.wuu()) {
               n.uWE(true);     // what the mode button's menu does after a mode is picked
               if (!n.wuu()) {
                  n.xcy();
               }
            }
         }
      } catch (Throwable t) {
         EditModes.log("Edit mode strip: could not switch the mode", t);
      }
      NocModes.syncHighlight(n, this);
   }
}
