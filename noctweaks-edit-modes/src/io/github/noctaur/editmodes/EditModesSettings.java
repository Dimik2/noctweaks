package io.github.noctaur.editmodes;

import bml.preferences.Page;
import bml.preferences.PreferenceProvider;
import bml.preferences.Preferences;
import bml.preferences.Section;

/** The Edit Modes Strip's option in Bitwig's Settings > User Interface: hide Bitwig's own mode button or keep it. */
public final class EditModesSettings implements PreferenceProvider {
   public EditModesSettings() {
   }

   @Override
   public void declare(Preferences preferences) {
      Section strip = preferences.section(Page.USER_INTERFACE, "noctweaks-edit-modes", "Edit Modes Strip");
      preferences.checkbox("hide_mode_button", "Hide the hold-to-open mode button")
         .in(strip)
         .value(NocModes::hideButton, NocModes::setHideButton);
   }
}
