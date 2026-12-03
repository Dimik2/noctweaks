package io.github.noctaur.trackpresets;

import bitwig.obf.*;
import com.bitwig.base.io.z2y;                                          // a library path (file + item inside)
import com.bitwig.windowing_system.Wkj;                                 // a drop's effect: NOT_ALLOWED, DEFAULT, COPY, MOVE, LINK
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Dropping track presets onto a folder in the Location column.
 *
 * Bitwig's drag and drop: as a drag moves, the widgets under the pointer are asked, deepest first, for the
 * drag session (dIW) that takes it at that point (dve.MRY(double, double, eob)); the session is told of the
 * drag entering (dJx), moving (dJz, answering the drop effect shown), leaving (dJy) and dropping (dJB).
 * The Location column's rows are drawn by a tree view (emX), which has a session of its own that asks the
 * view's drop acceptor row by row, and knows nothing of the folders this mod lists. The hooks on the view's
 * method put this class first: over a folder row, with track presets dragged, the session is a
 * {@link Session}, which shows Bitwig's own "onto this row" indicator and, on the drop, moves the files.
 */
final class FolderDrop {
   private FolderDrop() {
   }

   /** The drag session for a point of a tree view: the mod's own over a folder row, else what Bitwig chose. */
   static dIW session(emX tree, double x, double y, eob data, dIW original) {
      List<File> presets = presets(data);
      if (presets.isEmpty()) {
         return original;
      }
      emR row = tree.IwV(x, y);
      Object item = row == null ? null : unwrap(row.MRY());
      File folder = item instanceof Cp cp ? underRoot(cp.Grk()) : null;
      note(data, presets, x, y, item, folder, original);
      if (folder == null || moving(presets, folder).isEmpty()) {
         CURRENT = null;                                  // Bitwig's session takes over; nothing to keep
         return original;
      }
      Session s = CURRENT;
      if (s == null || s.tree != tree || !s.folder.equals(folder)) {
         s = new Session(tree, folder, row, tree.UNj(x, y));
         CURRENT = s;
      }
      return s;
   }

   /**
    * The diagnostics, apart from the decision: class names go through the mod loader's reflection bridge,
    * which can fail (it did while Patchbay re-prepared the runtime under a running Bitwig), and a drop must
    * not go with it.
    */
   private static void note(eob data, List<File> presets, double x, double y, Object item, File folder, dIW original) {
      try {
         if (LOGGED < 40) {
            String line = "tree drag: row " + (item == null ? "none" : item.getClass().getName() + " \"" + nameOf(item) + "\"")
                  + ", folder " + folder + ", Bitwig's session " + (original == null ? "none" : original.getClass().getName());
            if (!line.equals(LAST)) {
               LAST = line;
               LOGGED++;
               TrackPresets.log("Track presets: " + line + " (at " + (int) x + "," + (int) y + ")", null);
            }
         }
      } catch (Throwable t) {
         if (NOTED.add("diagnostics failed")) {
            TrackPresets.log("Track presets: drag diagnostics unavailable (the drop still works)", t);
         }
      }
   }

   /**
    * Whether a drag's data source (qIC) carries track presets, i.e. .bwproject files under Track Presets:
    * as library items (CH / wt), paths (z2y) or files. Used to keep Bitwig's "open as a project" drop
    * targets from acting on a drag of presets that is let go over the browser panel or the window.
    */
   static boolean carriesPresets(qIC source) {
      try {
         List<File> found = new ArrayList<>();
         List<?> carried = source.TMF();
         if (carried != null) {
            for (Object o : carried) {
               add(found, fileOf(o));
            }
         }
         add(found, fileOf(source.Hnt(wt.class)));
         add(found, fileOf(source.lYc()));
         File root = NocTracks.folder();
         for (File file : found) {
            if (NocTracks.within(file.getParentFile(), root)) {
               return true;
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: dragged source", t);
      }
      return false;
   }

   /** The folder, when it is Track Presets or one inside it; else null. */
   private static File underRoot(File folder) {
      File root = NocTracks.folder();
      for (File f = folder; f != null; f = f.getParentFile()) {
         if (f.equals(root)) {
            return folder;
         }
      }
      return null;
   }

   /** The presets not already in the folder. */
   private static List<File> moving(List<File> presets, File folder) {
      List<File> moving = new ArrayList<>();
      for (File file : presets) {
         if (!folder.equals(file.getParentFile())) {
            moving.add(file);
         }
      }
      return moving;
   }

   /** The track preset files a drag carries: as library items (CH / wt: file + path), paths (z2y) or files. */
   private static List<File> presets(eob data) {
      List<File> found = new ArrayList<>();
      try {
         List<?> carried = data.TMF();
         if (carried != null) {
            for (Object o : carried) {
               add(found, fileOf(o));
            }
         }
         for (Class<?> c : new Class<?>[]{CH.class, wt.class, z2y.class, File.class}) {
            List<?> items = data.Hnt(c);
            if (items != null) {
               for (Object o : items) {
                  add(found, fileOf(o));
               }
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: dragged files", t);
      }
      return found;
   }

   private static File fileOf(Object o) {
      if (o instanceof CH handle) {
         return handle.Grk();
      }
      if (o instanceof wt item) {
         return item.Grk();
      }
      if (o instanceof z2y path) {
         return path.cfM();
      }
      if (o instanceof File file) {
         return file;
      }
      return null;
   }

   private static void add(List<File> files, File file) {
      if (file != null && !files.contains(file) && NocTracks.isPresetFile(file)) {
         files.add(file);
      }
   }

   private static String describe(eob data) {
      StringBuilder sb = new StringBuilder(data.getClass().getName()).append(" [");
      try {
         List<?> carried = data.TMF();
         if (carried != null) {
            for (Object o : carried) {
               sb.append(o == null ? "null" : o.getClass().getName()).append(fileOf(o) != null ? "=" + fileOf(o) : "").append(", ");
            }
         }
      } catch (Throwable t) {
         sb.append(t);
      }
      return sb.append(']').toString();
   }

   private static String nameOf(Object item) {
      try {
         return item instanceof tM named ? named.wGc() : "";
      } catch (Throwable t) {
         return "?";
      }
   }

   /** A row's item may sit behind an adapter (KIt) or a supplier (LJt); the node itself is wanted. */
   private static Object unwrap(Object v) {
      try {
         for (int i = 0; i < 3 && v != null && !(v instanceof DZ); i++) {
            if (v instanceof KIt adapter) {
               v = adapter.MRY();
            } else if (v instanceof LJt supplier) {
               v = supplier.get();
            } else {
               break;
            }
         }
      } catch (Throwable ignored) {
         return null;
      }
      return v;
   }

   private static final java.util.Set<String> NOTED = java.util.concurrent.ConcurrentHashMap.newKeySet();
   private static volatile String LAST = "";
   private static volatile int LOGGED;
   private static volatile Session CURRENT;
   private static java.lang.ref.WeakReference<eob> LAST_DATA = new java.lang.ref.WeakReference<>(null);
   private static List<File> LAST_PRESETS = List.of();

   /**
    * The drag session over one folder row: the view's drop indicator sits on the row (emM: row, index, ONTO)
    * while the drag is there, the effect shown is COPY (what Bitwig's own browser drops show), and the drop
    * moves the dragged presets into the folder (the library watcher then re-lists them).
    */
   static final class Session implements dIW {
      final emX tree;
      final File folder;
      private final emR row;
      private final long index;

      Session(emX tree, File folder, emR row, long index) {
         this.tree = tree;
         this.folder = folder;
         this.row = row;
         this.index = index;
      }

      @Override
      public dve Nnn() {
         return tree;
      }

      @Override
      public void cfM(dJx enter) {
         indicate(true);
      }

      @Override
      public Wkj cfM(dJz over) {
         indicate(true);
         return Wkj.Hnt;
      }

      @Override
      public void cfM(dJy leave) {
         indicate(false);
         if (CURRENT == this) {
            CURRENT = null;
         }
      }

      @Override
      public Wkj cfM(dJB drop) {
         indicate(false);
         if (CURRENT == this) {
            CURRENT = null;
         }
         try {
            List<File> files = moving(presets(drop.MRY()), folder);
            TrackPresets.log("Track presets: drop of " + files.size() + " preset(s) onto " + folder.getName(), null);
            NocTracks.moveFiles(files, folder);
         } catch (Throwable t) {
            TrackPresets.log("Track presets: drop move", t);
            return Wkj.cfM;
         }
         return Wkj.Hnt;
      }

      private void indicate(boolean on) {
         try {
            tree.cfM(on && row != null && index >= 0 ? new emM(row, index, emN.Hnt) : null);   // emN.Hnt: ONTO the row
         } catch (Throwable t) {
            TrackPresets.log("Track presets: drop indicator", t);
         }
      }
   }
}
