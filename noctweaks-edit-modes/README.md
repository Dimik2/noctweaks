# Editor: Edit Modes Strip

Part of **NocTweaks** by noctaur.

**[Download the latest release](https://github.com/noctaur-dev/noctweaks/releases/tag/noctweaks-edit-modes-0.3.0)** (0.3.0), then add the zip in Patchbay with *Add Mod…*.

**New in 0.3.0:** click the lit mode to switch edit mode off, and a mode to switch it back on; the strip now
replaces Bitwig's hold-to-open button, with a setting to keep the button too. Thanks to
[Dimik2](https://github.com/Dimik2) for both
([#1](https://github.com/noctaur-dev/noctweaks/pull/1), [#2](https://github.com/noctaur-dev/noctweaks/pull/2)).

Bitwig 6 hides the editor's edit modes behind a hold-to-open button in the editor's bottom-left corner: the
note expressions in the piano roll, and Stretch, Gain, Pan, Transpose, Formant and Onsets in the audio
editor. This mod replaces that button with a strip of buttons, so each mode is one click away. A lit button
is the mode that's on; click it again to switch edit mode off.

To keep Bitwig's own hold-to-open button as well, untick **Settings > User Interface > Edit Modes Strip >
Hide the hold-to-open mode button**.

![The edit modes strip in the piano roll](images/edit-modes.gif)

It works the same in the audio editor, with Stretch, Gain, Pan, Transpose, Formant and Onsets:

![The edit modes strip in the audio editor](images/edit-modes-audio.png)

## Notes

- The strip uses Bitwig's own segmented buttons, bound to the same setting as the original button.
- The setting needs Patchbay's **Settings** framework, part of Patchbay.
- Thanks to [Dimik2](https://github.com/Dimik2) for the on/off fix and hiding the original button.
- Built against Bitwig 6.1.4, Patchbay's reference version, so Patchbay can run it on every Bitwig version it
  supports (6.0 to 6.1.7) on Windows, macOS and Linux. So far it has only been tested on Windows with 6.1.7.
- Not affiliated with Bitwig: an unofficial community project, not made, endorsed or supported by Bitwig GmbH.
