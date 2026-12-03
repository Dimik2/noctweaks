package io.github.noctaur.trackpresets;

import bitwig.obf.*;
import com.bitwig.base.geom.IBe;                                         // a box's direction: cfM across, MRY down
import com.bitwig.graphics.SYo;                                          // Bitwig's drawing surface
import com.bitwig.graphics.xWe;                                          // its rounded-rectangle helper
import java.util.List;

/**
 * The device chain of a track preset in the file-info pane, as a stack of chips: one per device, in order,
 * nested devices indented, each with Bitwig's browser badge for the device's kind (instrument, audio FX,
 * note FX), the device's name and, for a plug-in, the badge of its format (VST2, VST3, CLAP). The badges
 * are the browser's own coloured SVG icons, shown as plain images (dqT) so they keep their colours; an icon
 * button would paint them as a one-colour mask. A chip is a row of fixed height (the badge's 23 px canvas)
 * drawn like a device header: a rounded box in the panel grey, tinted by kind with the theme's own colours
 * (the accent for an instrument, the modular environment's event colour for a note FX, plain grey for an
 * audio FX; a plug-in's grey a step lighter than a Bitwig device's). The colours are read from the theme
 * at each paint, so a theme change follows.
 */
final class DeviceChain {
   private DeviceChain() {
   }

   private static final int MOST = 24;         // chips shown at most; the rest is a count
   private static final long INDENT = 10;      // per nesting level, in layout units
   private static final long HEIGHT = 23;      // a chip's height: the browser badges' canvas

   /** The chips, one under the other; "none" for an empty chain. */
   static dve widget(List<PresetInfo.Device> devices) {
      if (devices.isEmpty()) {
         return cEk.cfM((Object) "none");
      }
      dWb stack = dWb.UNj(2);
      int shown = Math.min(devices.size(), MOST);
      for (int i = 0; i < shown; i++) {
         PresetInfo.Device d = devices.get(i);
         dWb row = dWb.IwV(0);
         if (d.depth > 0) {
            row.Hnt(INDENT * Math.min(d.depth, 4));
         }
         row.HL(new Chip(d));                     // content-wide, at the row's start
         stack.HL(row);
      }
      if (devices.size() > shown) {
         stack.HL(cEk.cfM((Object) ("+" + (devices.size() - shown) + " more")));
      }
      return stack;
   }

   /** Bitwig's browser badge for a device's kind. */
   private static String kindIcon(PresetInfo.Device d) {
      return switch (d.kind) {
         case PresetInfo.Device.INSTRUMENT -> "browser/device_instrument.svg";
         case PresetInfo.Device.NOTE_FX -> "browser/device_note.svg";
         default -> "browser/device_audio.svg";
      };
   }

   /** Bitwig's browser badge for a plug-in's format; null for a Bitwig device. */
   private static String formatIcon(PresetInfo.Device d) {
      return switch (d.format) {
         case PresetInfo.Device.VST2 -> "browser/device_vst2.svg";
         case PresetInfo.Device.VST3 -> "browser/device_vst3.svg";
         case PresetInfo.Device.CLAP -> "browser/device_clap.svg";
         case PresetInfo.Device.OTHER -> "browser/device_plugin.svg";
         default -> null;
      };
   }

   /**
    * One device: a box across (kind badge, name, format badge) of fixed height, whose own paint fills a
    * rounded rectangle first, as a button paints its face (dAd: xWe.cfM with the line width as inset and a
    * 4 px radius). Without the fixed height the box's maximum height is unbounded and the pane hands it all
    * of its spare space.
    */
   static final class Chip extends dWb {
      private final PresetInfo.Device device;

      Chip(PresetInfo.Device device) {
         super();
         this.device = device;
         FzB(IBe.cfM);                              // across
         H_();                                      // ready, as dWb's own factories do
         TMF(3);                                    // gap between the parts
         MRY(new Sxr(HEIGHT));                      // height policy: fixed (MRY = height, a_ = width)
         Hnt(2L);                                   // left inset
         HL(dqT.cfM(kindIcon(device)));             // the badge as an image, in its own colours
         dve name = cEk.cfM((Object) device.name);
         name.E3(0.5f);                             // vertically centred in the chip
         HL(name);
         String format = formatIcon(device);
         if (format != null) {
            HL(dqT.cfM(format));
         }
         Hnt(2L);                                   // right inset
      }

      @Override
      public void cfM(SYo g) {
         try {
            iok fill = fill();
            if (fill != null) {
               long d = g.cfM(1L);                   // one pixel at the current scale
               xWe.cfM(g, d, d, d, Sxo() - 2.0 * d, yiX() - 2.0 * d, fill, fill, (int) g.cfM(4L));
            }
         } catch (Throwable t) {
            NocTracks.once("device chip paint", t);
         }
         super.cfM(g);
      }

      /** The chip's colour from the theme: a panel grey, mixed towards the kind's colour. */
      private iok fill() {
         eff colours = jl_().BAa();                 // the theme's colours, by name (as the bo Master mod reads them)
         eeY grey = colours.cfM(device.format == PresetInfo.Device.BITWIG ? "Grey 4" : "Grey 5");
         if (grey == null) {
            return null;
         }
         iok base = grey.cfM(this);
         eeY tint = switch (device.kind) {
            case PresetInfo.Device.INSTRUMENT -> colours.cfM("Accent (default)");
            case PresetInfo.Device.NOTE_FX -> colours.cfM("Event connection in modular environment");
            default -> null;
         };
         return tint == null ? base : base.cfM(tint.cfM(this), 0.4f);
      }
   }
}
