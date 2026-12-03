package io.github.noctaur.trackpresets;

import bitwig.obf.*;
import com.bitwig.base.async.oRV;
import com.bitwig.base.io.gJi;
import com.bitwig.base.io.z2y;
import com.bitwig.flt.app.CHR;                       // the app (its main window)
import com.bitwig.base.io.pYi;                                          // file name checks
import com.bitwig.flt.document.core.iface.WSA;
import com.bitwig.flt.document.core.iface.iYN;
import com.bitwig.flt.document.core.master.IbI;
import com.bitwig.flt.document.core.master.zwV;
import com.bitwig.flt.document.core.master.ruS;
import com.bitwig.flt.document.core.master.g2L;
import com.bitwig.flt.document.file.Uev;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * NocTweaks: track presets.
 *
 * Saves whole tracks (devices, plugin states, mixer settings, colour, name, clips) as files and adds them back
 * into a project, the way Bitwig itself copies tracks between two open projects. A preset is a small Bitwig
 * project holding just the saved tracks, stored in <My Library>/Track Presets/<Name>.bwproject.
 */
public final class NocTracks {
   static final String EXT = ".bwproject";        // indexed by Bitwig's browser as a project
   static final Source SOURCE = new Source();

   private NocTracks() {
   }

   // ------------------------------------------------------------------ menu

   public static void menu(dKW menu, dve owner, big header) {
      try {
         List<Object> tracks = selected(header);
         if (tracks.isEmpty()) {
            return;
         }

         menu.ELS();
         String what = tracks.size() == 1 ? "Track" : tracks.size() + " Tracks";
         String base = clean(name(tracks.get(0)));
         // Where to save: the Track Presets folder, each of its sub-folders, or a new one. When the track
         // sends to FX tracks, each place offers saving them (and the FX tracks) or leaving them out.
         dKW save = menu.Hnt("Save " + what + " as Track Preset");
         File root = folder();
         int fx = fxCount(tracks);
         String fxTracks = fx + " FX track" + (fx == 1 ? "" : "s");
         List<File> targets = new ArrayList<>();
         targets.add(root);
         targets.addAll(subfolders(root));
         for (File dir : targets) {
            String label = dir.equals(root) ? "Track Presets" : dir.getName();
            if (new File(dir, base + EXT).isFile()) {
               // Same name already saved there: replace it, or keep both by numbering the new one.
               dKW into = save.Hnt(label + "   (\"" + base + "\" is there)");
               String variant = variant(base, dir);
               if (fx > 0) {
                  String with = " with FX Sends (" + fxTracks + ")";
                  into.cfM("Replace \"" + base + "\"" + with, () -> save(tracks, base, dir, true));
                  into.cfM("Replace \"" + base + "\" without FX Sends", () -> save(tracks, base, dir, false));
                  into.ELS();
                  into.cfM("Save as New Variant \"" + variant + "\"" + with, () -> save(tracks, variant, dir, true));
                  into.cfM("Save as New Variant \"" + variant + "\" without FX Sends", () -> save(tracks, variant, dir, false));
               } else {
                  into.cfM("Replace \"" + base + "\"", () -> save(tracks, base, dir, false));
                  into.cfM("Save as New Variant \"" + variant + "\"", () -> save(tracks, variant, dir, false));
               }
            } else if (fx > 0) {
               dKW into = save.Hnt(label);
               into.cfM("With FX Sends (" + fxTracks + ")", () -> save(tracks, base, dir, true));
               into.cfM("Without FX Sends", () -> save(tracks, base, dir, false));
            } else {
               save.cfM(label, () -> save(tracks, base, dir, false));
            }
            if (dir.equals(root) && targets.size() > 1) {
               save.ELS();
            }
         }
         save.ELS();
         if (fx > 0) {
            dKW fresh = save.Hnt("New Folder\u2026");
            fresh.cfM("With FX Sends (" + fxTracks + ")",
               () -> promptName(owner, "New Folder", "", name -> save(tracks, base, new File(root, name), true)));
            fresh.cfM("Without FX Sends",
               () -> promptName(owner, "New Folder", "", name -> save(tracks, base, new File(root, name), false)));
         } else {
            save.cfM("New Folder\u2026", () -> promptName(owner, "New Folder", "", name -> save(tracks, base, new File(root, name), false)));
         }

         Object after = tracks.get(tracks.size() - 1);
         addPresetsMenu(menu.Hnt("Add Track Preset Below \"" + clean(name(after)) + "\""), f -> load(f, after, null));
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not build the menu", t);
      }
   }

   // Track views (one per open project window), seen when their track headers are made.
   private static final java.util.Set<ICh> VIEWS = java.util.Collections.newSetFromMap(
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>()));
   private static final java.util.Set<Object> MENUS = java.util.Collections.newSetFromMap(
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>()));

   private static volatile java.lang.ref.WeakReference<ICh> lastView = new java.lang.ref.WeakReference<>(null);

   /** Hook at the start of bhW(SWl): remember the project's track view (for its selected track). */
   public static void view(ICh view) {
      try {
         if (view != null) {
            VIEWS.add(view);
            lastView = new java.lang.ref.WeakReference<>(view);
         }
      } catch (Throwable ignored) {
      }
   }

   /** Hook at the end of the arranger's right-click menu (aZn): dead space and track lanes. */
   public static void arrangerMenu(dKW menu, Object document) {
      try {
         g2L doc = document instanceof g2L o ? o : null;
         if (doc == null) {
            return;
         }
         ICh found = null;
         synchronized (VIEWS) {
            for (ICh v : VIEWS) {
               try {
                  if (v.pYg() == doc) {
                     found = v;
                  }
               } catch (Throwable ignored) {
               }
            }
         }
         areaMenu(menu, found, doc);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not build the arranger menu", t);
      }
   }

   /** Hook at the end of aLW's right-click menu (the arranger timeline: empty space and lanes). */
   public static void laneMenu(dKW menu, Object timeline) {
      try {
         Object doc = ((aMh)timeline).TD2().gfw();
         arrangerMenu(menu, doc);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not build the timeline menu", t);
      }
   }

   /**
    * Hook on the result of pc2.jPB(Object, FAq): the track Bitwig makes from a dropped project file. For a
    * whole project that is the project's track list (shown as a group named "Project"); for a track preset
    * holding one track, use that track itself.
    */
   public static Object dropped(Object result, Object document, Object item) {
      try {
         if (!(item instanceof IbI faq)) {
            TrackPresets.log("Track presets: drop of " + kind(item) + ", not a library file", null);
            return result;
         }
         var where = faq.cfM();
         File f = where == null ? null : where.cfM();
         String p = f != null ? f.getPath() : String.valueOf(where);
         p = p.replace('\\', '/').toLowerCase(Locale.ROOT);
         if (!p.contains("track presets/") || p.contains("/.previous/")) {
            return result;   // not a track preset: a project dropped as usual
         }
         if (document instanceof g2L presetDoc) {
            PRESET_DOCS.add(presetDoc);
         }
         if (!(result instanceof ruS root)) {
            TrackPresets.log("Track presets: dropped " + p + " gave " + kind(result) + ", left as is", null);
            return result;
         }
         int n = root.ugU();   // top-level tracks (as when adding a preset from the menu)
         Object first = n == 1 ? root.FzB(0) : null;
         if (first instanceof zwV one) {
            TrackPresets.log("Track presets: dropped " + p + " as its track (" + kind(one) + ")", null);
            return one;
         }
         TrackPresets.log("Track presets: dropped " + p + " (" + n + " tracks, kept as a group)", null);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: drop check failed", t);
      }
      return result;
   }

   /** Track preset projects loaded for a drop (so their FX tracks come along when their tracks go in). */
   private static final java.util.Set<Object> PRESET_DOCS = java.util.Collections.newSetFromMap(
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>()));

   /**
    * Hook as a dropped project's tracks go in (DPq.cfM(IG1, oRV), at its first step): if they're a track preset's,
    * its FX tracks they send to follow, as new FX tracks, once the tracks are in.
    */
   static void dropping(List<?> tracks, ruS into) {
      try {
         if (tracks == null || tracks.isEmpty() || into == null) {
            return;
         }
         Object d = ((WSA) tracks.get(0)).apV();
         if (!(d instanceof g2L preset) || !PRESET_DOCS.contains(preset)) {
            return;   // not a track preset
         }
         SendFx.bring(new ArrayList<Object>(tracks), preset, into, SendFx.snapshot(SendFx.tracks(into)), "dropped preset");
      } catch (Throwable t) {
         TrackPresets.log("Track presets: FX tracks for a drop", t);
      }
   }

   /** "0" when this dropped file is a track preset holding one track (so only that track is added), else null. */
   static String dropIndex(g2L doc, z2y file) {
      File f = file.cfM();
      String p = (f != null ? f.getPath() : String.valueOf(file)).replace('\\', '/').toLowerCase(Locale.ROOT);
      if (!p.contains("track presets/") || p.contains("/.previous/")) {
         return null;   // a project: dropped as a group, as usual
      }
      PRESET_DOCS.add(doc);
      ruS root = doc.spd();
      int n = root == null ? 0 : root.ugU();   // top-level tracks
      if (n != 1) {
         TrackPresets.log("Track presets: dropped " + p + " (" + n + " tracks, kept as a group)", null);
         return null;
      }
      List<?> all = root.E1b();               // the list Bitwig picks the sub-item from
      Object first = root.FzB(0);
      int index = all.indexOf(first);
      if (index < 0) {
         TrackPresets.log("Track presets: dropped " + p + ": its track isn't in the list, kept as a group", null);
         return null;
      }
      TrackPresets.log("Track presets: dropped " + p + " as its track (#" + index + ")", null);
      return String.valueOf(index);
   }

   private static String kind(Object o) {
      return o == null ? "null" : o.getClass().getName();
   }

   /** Hook in aYD.IYM(duK, dKG) after the "Add … Track" items of a panel's background menu. */
   public static void panelMenu(dKW menu, Object panel) {
      try {
         arrangerMenu(menu, ((aBW)panel).mtS());
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not build the panel menu", t);
      }
   }

   /** Hook at the end of aZr's right-click menu. */
   public static void areaMenu(dKW menu, ICh view) {
      Object d = null;
      try {
         d = view.pYg();
      } catch (Throwable ignored) {
      }
      areaMenu(menu, view, d instanceof g2L o ? o : null);
   }

   private static void areaMenu(dKW menu, ICh view, g2L doc) {
      try {
         if (menu == null || !MENUS.add(menu)) {
            return;   // already added to this menu
         }
         Object cursor = null;
         try {
            cursor = view == null ? null : view.LIK();   // the selected track
         } catch (Throwable ignored) {
         }
         if (doc == null && cursor != null) {
            doc = document(cursor);
         }
         if (doc == null) {
            TrackPresets.log("Track presets: menu without a project, not adding presets", null);
            return;
         }
         final Object after = cursor instanceof WSA && document(cursor) == doc ? cursor : null;
         final g2L into = doc;
         menu.ELS();
         String where = after == null ? " (at the End)" : " Below \"" + clean(name(after)) + "\"";
         addPresetsMenu(menu.Hnt("Add Track Preset" + where), f -> load(f, after, into));
         menu.cfM("New Track Preset Folder\u2026", () -> promptName(menu, "New Track Preset Folder", "", name -> {
            File dir = new File(folder(), name);
            if (dir.mkdirs() || dir.isDirectory()) {
               TrackPresets.log("Track presets: folder " + dir + " created", null);
            } else {
               TrackPresets.log("Track presets: folder " + dir + " could not be created", null);
            }
         }));
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not build the arranger menu", t);
      }
   }

   /**
    * The presets, as submenus: Collections (each collection that holds a preset, with those presets), Folders
    * (each folder of Track Presets, as nested submenus) and All (every preset), then Open Track Presets Folder.
    */
   private static void addPresetsMenu(dKW insert, java.util.function.Consumer<File> pick) {
      File[] presets = presets();
      if (presets.length == 0) {
         insert.cfM("(none saved yet: right-click a track > Save Track as Track Preset)", () -> {
         });
      } else {
         dKW collections = null;
         try {
            for (Object o : EE.UNj().Cuu()) {   // the user's collections
               if (!(o instanceof GK fw)) {
                  continue;
               }
               List<File> in = new ArrayList<>();
               for (File f : presets) {
                  try {
                     if (fw.cfM(new z2y(f))) {   // the collection holds this file
                        in.add(f);
                     }
                  } catch (Throwable ignored) {
                  }
               }
               if (!in.isEmpty()) {
                  if (collections == null) {
                     collections = insert.Hnt("Collections");
                  }
                  dKW sub = collections.Hnt(String.valueOf(fw.IwV()).replace("/", "  ›  "));
                  for (File f : in) {
                     sub.cfM(title(f), () -> pick.accept(f));
                  }
               }
            }
         } catch (Throwable t) {
            TrackPresets.log("Track presets: could not list collections", t);
         }
         try {
            addFoldersMenu(insert, presets, pick);
         } catch (Throwable t) {
            TrackPresets.log("Track presets: could not list folders", t);
         }
         dKW all = insert.Hnt("All");
         for (File f : presets) {
            all.cfM(title(f), () -> pick.accept(f));
         }
      }
      insert.ELS();
      insert.cfM("Open Track Presets Folder", NocTracks::openFolder);
   }

   /**
    * Folders, like Collections: each folder of Track Presets that holds a preset (in it or in a folder inside
    * it) as a submenu, its own folders first, then its presets by name. Nothing when no preset is in a folder.
    */
   private static void addFoldersMenu(dKW insert, File[] presets, java.util.function.Consumer<File> pick) {
      File root = folder();
      List<File> nested = new ArrayList<>();
      for (File f : presets) {
         File parent = f.getParentFile();
         if (parent != null && !parent.getAbsoluteFile().equals(root.getAbsoluteFile())) {
            nested.add(f);
         }
      }
      if (nested.isEmpty()) {
         return;
      }
      dKW folders = insert.Hnt("Folders");
      addFolderLevel(folders, root, nested, pick, 0);
   }

   /** One folder's level: a submenu per sub-folder holding presets, then the presets directly in it. */
   private static void addFolderLevel(dKW menu, File dir, List<File> presets, java.util.function.Consumer<File> pick,
      int depth) {
      for (File sub : subfolders(dir)) {
         if (depth < 6 && holdsAny(sub, presets)) {
            addFolderLevel(menu.Hnt(sub.getName()), sub, presets, pick, depth + 1);
         }
      }
      if (depth == 0) {
         return;   // the top level's own presets are in All
      }
      File here = dir.getAbsoluteFile();
      for (File f : presets) {
         File parent = f.getParentFile();
         if (parent != null && parent.getAbsoluteFile().equals(here)) {
            String n = f.getName();
            menu.cfM(n.substring(0, n.length() - EXT.length()), () -> pick.accept(f));
         }
      }
   }

   /** Whether any of the presets is in this folder or a folder inside it. */
   private static boolean holdsAny(File dir, List<File> presets) {
      String path = dir.getAbsolutePath() + File.separator;
      for (File f : presets) {
         if (f.getAbsolutePath().startsWith(path)) {
            return true;
         }
      }
      return false;
   }

   /**
    * The sub-folders of a folder, sorted; hidden ones (.previous) left out. Listed again only when the
    * folder's modification time changed (it does when an entry is added, removed or renamed), since the
    * Location column asks after every one of its updates.
    */
   static List<File> subfolders(File root) {
      String key = root.getPath();
      long stamp = root.lastModified();
      Object[] cached = SUBFOLDERS.get(key);
      if (cached != null && (Long) cached[0] == stamp) {
         @SuppressWarnings("unchecked") List<File> list = (List<File>) cached[1];
         return new ArrayList<>(list);
      }
      File[] subs = root.listFiles(f -> f.isDirectory() && !f.getName().startsWith("."));
      List<File> list = new ArrayList<>();
      if (subs != null) {
         Arrays.sort(subs, Comparator.comparing(f -> f.getName().toLowerCase(Locale.ROOT)));
         list.addAll(Arrays.asList(subs));
      }
      SUBFOLDERS.put(key, new Object[]{stamp, List.copyOf(list)});
      return list;
   }

   private static final java.util.Map<String, Object[]> SUBFOLDERS = new java.util.concurrent.ConcurrentHashMap<>();

   /** Every sub-folder down to four levels, with "parent \u203a child" labels, in tree order. */
   private static void collectFolders(File dir, String prefix, int depth, List<File> dirs, List<String> labels) {
      for (File sub : subfolders(dir)) {
         dirs.add(sub);
         labels.add(prefix + sub.getName());
         if (depth < 4) {
            collectFolders(sub, prefix + sub.getName() + " \u203a ", depth + 1, dirs, labels);
         }
      }
   }

   /** "Name 2", "Name 3"… : the first that isn't saved yet in `dir`. */
   static String variant(String base, File dir) {
      String stem = base;
      for (int i = 2; ; i++) {
         String n = stem + " " + i;
         if (!new File(dir, n + EXT).exists()) {
            return n;
         }
      }
   }

   private static List<Object> selected(big header) {
      List<Object> out = new ArrayList<>();
      try {
         for (Object o : header.UNj().FzB()) {
            if (o instanceof WSA) {
               out.add(o);
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: no track selection", t);
      }
      return out;
   }

   // ------------------------------------------------------------------ save

   /** How many FX tracks the tracks send to (following FX tracks that send on); 0 if none or unknown. */
   static int fxCount(List<Object> tracks) {
      try {
         g2L src = document(tracks.get(0));
         return src == null ? 0 : SendFx.needed(SendFx.channels(SendFx.walk(tracks)), src.spd()).size();
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not look at the sends", t);
         return 0;
      }
   }

   /**
    * Saves the tracks as `<dir>/<base>.bwproject`; `dir` is the Track Presets folder or one inside it. With
    * sends, the FX tracks they send to go in it too, with the send levels.
    */
   static void save(List<Object> tracks, String base, File dir, boolean withSends) {
      try {
         Object first = tracks.get(0);
         g2L src = document(first);
         if (src == null) {
            TrackPresets.log("Track presets: can't find the project of this track (" + first.getClass().getName() + ")", null);
            return;
         }

         dir.mkdirs();
         File out = new File(dir, base + EXT);
         if (out.exists()) {
            // Same name: replace it, keeping the previous version in .previous
            File keep = new File(dir, ".previous");
            keep.mkdirs();
            java.nio.file.Files.move(out.toPath(), new File(keep, base + " " + System.currentTimeMillis() + EXT).toPath(),
               java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         }

         // A new, unopened project holding copies of the tracks (as Bitwig does for .bwclip files and
         // for dragging tracks onto a new project tab).
         g2L doc = g2L.qwJ();
         doc.TMF(src.nfq());
         try {
            doc.spd().HL(src.spd().jOH().fFs().UNj());
         } catch (Throwable t) {
            TrackPresets.log("Track presets: tempo not copied", t);
         }
         final File target = out;
         final boolean[] written = {false};
         // the FX tracks the saved tracks send to (and those they send to): saved with them
         final List<xJo> srcChannels = SendFx.channels(SendFx.walk(tracks));
         final List<xJo> fx = withSends ? SendFx.needed(srcChannels, src.spd()) : new ArrayList<>();
         Runnable write = () -> {
            synchronized (written) {
               if (written[0]) {
                  return;
               }
               written[0] = true;
            }
            try {
               int n = doc.spd().ugU();
               Uev.Hnt().MRY(doc, target);
               TrackPresets.log("Track presets: saved " + n + " of " + tracks.size() + " track(s) to " + target
                  + (n == 0 ? " (EMPTY: tracks " + describe(tracks, src) + ")" : ""), null);
               // Plug-in states live in separate files; put them inside the preset like a saved project does.
               Thread t = new Thread(() -> embedPluginStates(target), "Track preset plug-in states");
               t.setDaemon(true);
               t.start();
            } catch (Throwable t) {
               TrackPresets.log("Track presets: writing " + target + " failed", t);
            }
         };
         // Then the FX tracks, with the copies' sends set as the originals' (Bitwig's paste makes new sends at
         // its defaults), then write.
         final java.util.concurrent.atomic.AtomicBoolean staged = new java.util.concurrent.atomic.AtomicBoolean();
         Runnable withFx = () -> {
            if (!staged.compareAndSet(false, true)) {
               return;
            }
            if (fx.isEmpty()) {
               write.run();
               return;
            }
            try {
               ruS proot = doc.spd();
               java.util.Set<Object> before = SendFx.snapshot(SendFx.fxTracks(proot));
               proot.MRY(new ArrayList<Object>(fx), proot.zpW(), true, null);
               SendFx.when(() -> SendFx.added(SendFx.fxTracks(proot), before).size() >= fx.size(), () -> {
                  List<xJo> newFx = SendFx.added(SendFx.fxTracks(proot), before);
                  List<xJo> from = new ArrayList<>(srcChannels);
                  from.addAll(fx);
                  List<xJo> to = SendFx.channels(SendFx.walk(SendFx.tracks(proot)));
                  to.addAll(newFx);
                  int n = SendFx.copySends(from, to, fx, newFx);
                  TrackPresets.log("Track presets: saving " + fx.size() + " FX track(s) with " + base + ", " + n + " send(s)"
                     + (from.size() == to.size() ? "" : " (" + from.size() + " channels, " + to.size() + " copied)"), null);
                  write.run();
               }, () -> {
                  TrackPresets.log("Track presets: the FX tracks didn't copy; saving " + base + " without them", null);
                  write.run();
               }, 5000);
            } catch (Throwable t) {
               TrackPresets.log("Track presets: could not add the FX tracks", t);
               write.run();
            }
         };
         // Copying can finish later (plug-in states come from the audio engine): go on when it's done.
         doc.spd().cfM(new ArrayList<Object>(tracks), 0, true, new oRV() {
            @Override
            public void cfM(Object result) {
               Fq.MRY(withFx);
            }

            @Override
            public void cfM(Exception e) {
               TrackPresets.log("Track presets: copying the track failed", e);
               Fq.MRY(withFx);
            }
         }, null);
         // In case the copy never reports back.
         TIMER.schedule(new java.util.TimerTask() {
            @Override
            public void run() {
               Fq.cfM(withFx);
            }
         }, 8000);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: save failed", t);
      }
   }

   private static final java.util.Timer TIMER = new java.util.Timer("track-presets", true);

   private static final java.util.regex.Pattern STATE_FILE = java.util.regex.Pattern.compile(
      "([0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12})\\.[A-Za-z]");

   /**
    * A Bitwig project file is a header, the document, then a zip of "plugin-states/<file>" entries whose
    * start is stored in the header (characters 24-40, hex). Bitwig's plain document writer leaves the zip
    * out, so the preset only names its plug-in state files. This adds them (waiting a few seconds for
    * ones the audio engine is still writing).
    */
   static void embedPluginStates(File target) {
      File dir;
      try {
         dir = iJW.Nnn();
      } catch (Throwable t) {
         TrackPresets.log("Track presets: plug-in state folder not found", t);
         return;
      }
      embedPluginStates(target, dir);
   }

   static void embedPluginStates(File target, File dir) {
      try {
         byte[] data = java.nio.file.Files.readAllBytes(target.toPath());
         if (data.length < 40 || data[0] != 'B' || data[1] != 't' || data[2] != 'W' || data[3] != 'g') {
            TrackPresets.log("Track presets: " + target.getName() + " has an unexpected header; plug-in states not added", null);
            return;
         }
         long resources = Long.parseLong(new String(data, 24, 16, java.nio.charset.StandardCharsets.US_ASCII), 16);
         if (resources != 0) {
            return;   // already has them
         }
         // Plug-in state files are named <uuid>.<extension>; find the uuids the document names that way.
         java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<>();
         java.util.regex.Matcher m = STATE_FILE.matcher(new String(data, java.nio.charset.StandardCharsets.ISO_8859_1));
         while (m.find()) {
            ids.add(m.group(1).toLowerCase(Locale.ROOT));
         }
         if (ids.isEmpty()) {
            return;
         }
         List<File> files = new ArrayList<>();
         List<String> missing = new ArrayList<>();
         for (int wait = 0; wait < 40; wait++) {
            files.clear();
            missing.clear();
            File[] all = dir.listFiles();
            for (String id : ids) {
               File found = null;
               if (all != null) {
                  for (File f : all) {
                     if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).startsWith(id + ".")) {
                        found = f;
                     }
                  }
               }
               if (found == null) {
                  missing.add(id);
               } else {
                  files.add(found);
               }
            }
            if (missing.isEmpty()) {
               break;
            }
            Thread.sleep(250);
         }
         java.io.ByteArrayOutputStream zipBytes = new java.io.ByteArrayOutputStream();
         int added = 0;
         try (java.util.zip.ZipOutputStream zip = new java.util.zip.ZipOutputStream(zipBytes)) {
            for (File f : files) {
               zip.putNextEntry(new java.util.zip.ZipEntry("plugin-states/" + f.getName()));
               zip.write(java.nio.file.Files.readAllBytes(f.toPath()));
               zip.closeEntry();
               added++;
            }
         }
         if (added == 0) {
            TrackPresets.log("Track presets: no plug-in state files found for " + target.getName() + " (missing " + missing + ")", null);
            return;
         }
         byte[] header = String.format("%016x", (long)data.length).getBytes(java.nio.charset.StandardCharsets.US_ASCII);
         System.arraycopy(header, 0, data, 24, 16);
         File tmp = new File(target.getParentFile(), target.getName() + ".tmp");
         try (java.io.OutputStream out = new java.io.FileOutputStream(tmp)) {
            out.write(data);
            zipBytes.writeTo(out);
         }
         java.nio.file.Files.move(tmp.toPath(), target.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
         TrackPresets.log("Track presets: added " + added + " plug-in state(s) to " + target.getName()
            + (missing.isEmpty() ? "" : " (still missing " + missing + ")"), null);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not add plug-in states to " + target, t);
      }
   }

   // ------------------------------------------------------------------ load

   static void load(File file, Object after, g2L project) {
      load(file, after, project, false);
   }

   /** Adds a preset's tracks after the given track (or just before it), or at the end of the project. */
   static void load(File file, Object after, g2L project, boolean before) {
      try {
         g2L dst = after != null ? document(after) : project;
         if (dst == null) {
            TrackPresets.log("Track presets: can't find the project to insert into", null);
            return;
         }
         try {
            qBz.cfM(file);   // unpack the preset's plug-in states (as Bitwig does for packaged files)
         } catch (Throwable ignored) {
            // no plug-in states inside (older preset or none needed)
         }
         g2L preset = g2L.cfM(file, iJW.UNj());
         ruS from = preset.spd();
         List<Object> tracks = new ArrayList<>();
         for (int i = 0; i < from.ugU(); i++) {
            tracks.add(from.FzB(i));
         }
         if (tracks.isEmpty()) {
            TrackPresets.log("Track presets: " + file.getName() + " has no tracks", null);
            return;
         }

         ruS into = dst.spd();
         int at = into.ugU();
         try {
            int i = after == null ? -1 : into.FzB((WSA)after);
            if (i >= 0) {
               at = before ? i : i + 1;
            }
         } catch (Throwable ignored) {
            // nested track (inside a group): add at the end of the project
         }
         java.util.Set<Object> already = SendFx.snapshot(SendFx.tracks(into));
         into.FzB(tracks, at, true, null);
         TrackPresets.log("Track presets: inserted " + tracks.size() + " track(s) from " + file.getName() + " at " + at, null);
         SendFx.bring(tracks, preset, into, already, file.getName());   // and the FX tracks they send to
      } catch (Throwable t) {
         TrackPresets.log("Track presets: insert failed", t);
      }
   }

   // ------------------------------------------------------------------ Tracks sidebar button

   /** Browser button listing the track presets (projects in My Library/Track Presets). */
   static final class Source extends Vu {
      @Override
      public String E3() {
         return "suite_tracks";
      }

      @Override
      public String in_() {
         return "Tracks";
      }

      @Override
      public List FzB() {
         return List.of("tracks", "track presets");
      }

      @Override
      public java.util.Set wGc() {
         return java.util.Set.of(qD.E3);   // projects
      }

      /** The button's image (the Browser mod can replace it with an icon of the user's choice). */
      @Override
      public java.net.URI hUR() {
         java.net.URI bitwig = null;
         try {
            bitwig = super.hUR();   // the Browser mod puts an icon chosen for @tracks here
            if (bitwig != null && "file".equals(bitwig.getScheme()) && new File(bitwig).isFile()) {
               return bitwig;
            }
         } catch (Throwable ignored) {
         }
         try {
            return TrackPresets.MOD.resource("icons").resolve("tracks.png").toUri();
         } catch (Throwable t) {
            return bitwig;
         }
      }

      @Override
      public Wo TtY() {
         return Wo.MRY;
      }

      @Override
      public M22 MRY(EE dn) {
         if (!asked) {
            asked = true;
            TrackPresets.log("Tracks button: searching for track presets", null);
         }
         return PresetsOnly.INSTANCE;
      }
   }

   private static volatile boolean asked;

   public static Vu source() {
      return SOURCE;
   }

   /** Matches files under a "Track Presets" folder; judged per file. */
   static final class PresetsOnly extends M22 {
      static final PresetsOnly INSTANCE = new PresetsOnly();

      @Override
      public nCp cfM(pAe cursor, Ihc context) {
         return new InFolder(cursor);
      }

      @Override
      public void a_(gJi out) {
      }

      @Override
      public boolean cfM(M22 other) {
         return other instanceof PresetsOnly;
      }

      @Override
      public int MRY() {
         return 3;
      }

      @Override
      public void cfM(List list) {
      }

      @Override
      public java.util.Set cfM(flj kind) {
         return null;
      }
   }


   static final class InFolder extends nCp {
      private final pAe cursor;

      InFolder(pAe cursor) {
         this.cursor = cursor;
      }

      @Override
      public void cfM() {
      }

      @Override
      public INH cfM(INH parent) {
         return INH.MRY;   // decide per file
      }

      @Override
      public void Hnt() {
      }

      @Override
      public boolean MRY() {
         try {
            return isPreset(cursor);
         } catch (Throwable t) {
            once("matching a project item", t);
            return false;
         }
      }
   }

   /** True for a browser item stored under a "Track Presets" folder. */
   static boolean isPreset(pAe cursor) {
      String full = "", dir = "", name = "", root = "";
      try {
         try {
            full = String.valueOf(cursor.lYc());   // path inside the location, folders included
         } catch (Throwable ignored) {
         }
         try {
            dir = String.valueOf(cursor.IwV());
         } catch (Throwable ignored) {
         }
         try {
            name = String.valueOf(cursor.UNj());
         } catch (Throwable ignored) {
         }
         try {
            EX dd = ((Ph)cursor).UZr();
            root = dd == null || dd.MJ() == null ? "" : dd.MJ().getPath();
         } catch (Throwable ignored) {
         }
         String all = ("/" + root + "/" + full + "|/" + root + "/" + dir + "/" + name).replace('\\', '/').toLowerCase(Locale.ROOT);
         boolean in = !all.contains("/.previous/") && all.contains("/track presets/");
         if (SEEN.size() < 12 && SEEN.add(full + "|" + dir)) {
            TrackPresets.log("Tracks: project item path='" + full + "' dir='" + dir + "' name='" + name + "' in '" + root + "' -> " + in, null);
         }
         return in;
      } catch (Throwable t) {
         return false;
      }
   }

   private static final java.util.Set<String> SEEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

   /** Hook at the start of cAX(qg...): the main browser also searches projects, so track presets can show. */
   public static qD[] kinds(qD[] kinds) {
      try {
         for (qD k : kinds) {
            if (k == qD.E3) {
               return kinds;
            }
         }
         qD[] out = Arrays.copyOf(kinds, kinds.length + 1);
         out[kinds.length] = qD.E3;
         return out;
      } catch (Throwable t) {
         return kinds;
      }
   }

   // ------------------------------------------------------------------ helpers

   private static String describe(List<Object> tracks, g2L src) {
      StringBuilder b = new StringBuilder();
      for (Object t : tracks) {
         g2L d = document(t);
         b.append(t.getClass().getSimpleName()).append(d == src ? " in this project" : d == null ? " no project" : " in another project").append("; ");
      }
      return b.toString();
   }

   private static g2L document(Object track) {
      try {
         Object d = ((WSA)track).apV();
         return d instanceof g2L o ? o : null;
      } catch (Throwable t) {
         return null;
      }
   }

   private static String name(Object track) {
      try {
         String n = ((iYN)track).cb_();
         return n == null || n.isBlank() ? "Track" : n;
      } catch (Throwable t) {
         return "Track";
      }
   }

   private static String clean(String n) {
      String s = n.replaceAll("[<>:\"/\\\\|?*\\x00-\\x1f]", " ").strip();
      return s.isEmpty() ? "Track" : s;
   }

   /** Bitwig's My Library location (EX), or null. */
   static EX myLibrary() {
      try {
         EE dn = EE.UNj();
         for (List<?> list : List.of(dn.OzW(), dn.UZr(), dn.NC(), dn.BNq(), dn.E1b())) {
            for (Object o : list) {
               if (o instanceof EX dd && "MY_LIBRARY".equals(String.valueOf(dd.E3())) && dd.MJ() != null) {
                  return dd;
               }
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: My Library not found", t);
      }
      return null;
   }

   /** <My Library>/Track Presets, so Bitwig's browser indexes the presets (as projects). */
   static File folder() {
      EX library = myLibrary();
      if (library != null) {
         return new File(library.MJ(), "Track Presets");
      }
      return new File(System.getProperty("user.home"), "Documents/Bitwig Studio/Library/Track Presets");
   }

   // ------------------------------------------------------------------ the Location column

   /**
    * The Location column (FE) builds its folder tree from the results: for each item it walks the file's
    * folder components, finding or creating a node per folder (EX.cfM(Ph, KI, int, String), which only
    * needs the parent tree and the name). An empty folder is never walked, so a new one would stay
    * invisible until a preset is in it. Once the walk is done (before the tree is pruned and merged into
    * the shown one), when the Tracks view is showing, the sub-folders of Track Presets missing from the
    * tree are added the same way: they are the empty ones, so a count of 0 is right.
    */
   static void locationFolders(FE column) {
      Jp session = column.zpW();
      if (session == null || session.Scv() != SOURCE) {
         return;
      }
      EX library = myLibrary();
      if (library == null) {
         note("no My Library location");
         return;
      }
      File root = folder();
      DZ location = column.Hnt(library);              // the "My Library" node, as the column's own pass gets it
      if (!(location instanceof KI tree)) {           // a node is the tree of its children (FE casts it so)
         note("location node is " + (location == null ? "null" : location.getClass().getName()));
         return;
      }
      DZ presets = tree.UNj(root.getName());          // "Track Presets": there once any preset is listed
      if (!(presets instanceof KI presetsTree)) {
         note("no Track Presets node yet under " + location.getClass().getName() + " (" + tree.hbP().size() + " children)");
         return;
      }
      int added = addFolderNodes(library, presetsTree, root, 1);
      if (added > 0) {
         TrackPresets.log("Track presets: " + added + " folder node(s) added to the Location tree", null);
      }
   }

   /**
    * After Bitwig refreshed a column's visibility: the Tracks view's Location column is shown whatever the
    * result holds. Bitwig hides it when the result is empty, i.e. when an empty folder was chosen, and the
    * column has to stay so another folder can be chosen.
    */
   static void columnStays(DC column) {
      if (!(column instanceof FE)) {
         return;
      }
      Jp session = column.zpW();
      if (session != null && session.Scv() == SOURCE) {
         column.IwV(true);                                // shown (DD.IwV(boolean), what the refresh itself calls)
      }
   }

   /**
    * The Location column's right-click menu on a folder of Track Presets, or Track Presets itself: New
    * Folder…, made inside it. The library watcher notices the folder and the tree lists it, empty.
    */
   static void columnMenu(dKW menu, List<?> items) {
      if (items == null || items.size() != 1) {
         return;
      }
      Object item = items.get(0);
      if (item instanceof KIt adapter) {
         item = adapter.MRY();
      }
      if (!(item instanceof Cp cp)) {
         return;
      }
      File dir;
      try {
         dir = cp.Grk();
      } catch (Throwable t) {
         return;                                       // a node without a folder behind it
      }
      if (dir == null || !within(dir, folder())) {
         return;
      }
      final File parent = dir;
      menu.ELS();
      if (!dir.equals(folder())) {
         menu.cfM("Rename Folder\u2026", () -> promptName(menu, "Rename Folder", parent.getName(),
            name -> renameFolder(parent, name)));
      }
      menu.cfM("New Folder\u2026", () -> promptName(menu, "New Folder", "", name -> {
         File sub = new File(parent, name);
         if (sub.mkdirs() || sub.isDirectory()) {
            TrackPresets.log("Track presets: folder " + sub + " created", null);
         } else {
            TrackPresets.log("Track presets: folder " + sub + " could not be created", null);
         }
      }));
   }

   /**
    * Before Bitwig deletes files: each folder inside Track Presets (not Track Presets itself) has its presets,
    * in it or in folders inside it, moved to the Track Presets folder (a name already there gets a number), so
    * that deleting the folder never deletes a preset.
    */
   static void beforeDelete(java.util.Collection<?> files) {
      if (files == null) {
         return;
      }
      File root = folder();
      for (Object o : new ArrayList<Object>(files)) {
         if (!(o instanceof File dir) || !dir.isDirectory() || dir.equals(root) || !within(dir, root)) {
            continue;
         }
         List<File> found = new ArrayList<>();
         collectPresets(dir, found, 0);
         int moved = 0;
         for (File f : found) {
            File dst = freeName(root, f.getName());
            try {
               java.nio.file.Files.move(f.toPath(), dst.toPath());
               moved++;
            } catch (Throwable t) {
               TrackPresets.log("Track presets: could not move \"" + f.getName() + "\" out of " + dir, t);
            }
         }
         TrackPresets.log("Track presets: deleting folder " + dir.getName() + ": " + moved + " preset(s) moved to Track Presets first", null);
      }
   }

   /** name.bwproject in dir, or "name 2.bwproject", "name 3.bwproject"... if taken. */
   private static File freeName(File dir, String fileName) {
      File f = new File(dir, fileName);
      String base = fileName.substring(0, fileName.length() - EXT.length());
      for (int n = 2; f.exists() && n < 1000; n++) {
         f = new File(dir, base + " " + n + EXT);
      }
      return f;
   }

   /** Renames a folder inside Track Presets; a name already used there leaves it as it is. */
   static void renameFolder(File dir, String name) {
      try {
         File dst = new File(dir.getParentFile(), name);
         if (dst.equals(dir)) {
            return;
         }
         if (dst.exists() && !dst.getName().equalsIgnoreCase(dir.getName())) {
            TrackPresets.log("Track presets: not renamed, \"" + name + "\" already exists in " + dir.getParentFile(), null);
            return;
         }
         java.nio.file.Files.move(dir.toPath(), dst.toPath());
         TrackPresets.log("Track presets: folder " + dir.getName() + " renamed to " + name, null);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not rename " + dir, t);
      }
   }

   /** Whether a folder is the given root or inside it. */
   static boolean within(File dir, File root) {
      for (File f = dir; f != null; f = f.getParentFile()) {
         if (f.equals(root)) {
            return true;
         }
      }
      return false;
   }

   /**
    * DC.MJs(): a column finishing an update, full (hT_: prune and merge the rebuilt tree into the shown one)
    * or not. For the Tracks view's Location column, any sub-folder of Track Presets missing from the SHOWN
    * tree is put back afterwards and the view refreshed: an empty folder node can be dropped from the shown
    * tree outside the update path (seen after clicking around; cause not found), and this makes it a
    * flicker at most.
    */
   static void columnUpdated(DC column) {
      if (!(column instanceof FE) || IN_COLUMN_UPDATE) {
         return;
      }
      Jp session = column.zpW();
      if (session == null || session.Scv() != SOURCE) {
         return;
      }
      KI presets = presetsTree(((Eg) column).MRY);      // the shown tree (the rebuilt one is merged into it)
      EX library = presets == null ? null : myLibrary();
      if (library == null) {
         return;
      }
      IN_COLUMN_UPDATE = true;
      try {
         int added = addFolderNodes(library, presets, folder(), 1);
         if (added > 0) {
            column.luv();                               // the view, once more
            if (UPDATES_LOGGED < 40) {
               UPDATES_LOGGED++;
               TrackPresets.log("Track presets: " + added + " folder node(s) put back into the shown Location tree: " + summary(presets), null);
            }
         }
         boolean first = SHOWN.add(session);              // the first time this browser shows the Tracks view
         if (OPEN_PRESETS || first) {
            OPEN_PRESETS = false;
            openPresets((Eg) column, presets);
            expandColumn(column);
         }
      } finally {
         IN_COLUMN_UPDATE = false;
      }
   }

   private static volatile boolean OPEN_PRESETS;
   private static final java.util.Set<Jp> SHOWN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

   /**
    * Expands the Location column (out of the filter strip into its tree), once the column's update is over.
    * Done from the column's own update, so the column is built and on screen, which is not yet the case when
    * the source is chosen the first time.
    */
   private static void expandColumn(DC column) {
      Fq.cfM(() -> {
         try {
            boolean before = column.iAj();          // iAj: expanded?
            if (!before) {
               column.ejd();                        // expand it, as Bitwig's Focus Location Column does
            }
            if (UPDATES_LOGGED < 40) {
               UPDATES_LOGGED++;
               TrackPresets.log("Track presets: Location column " + (before ? "already expanded" : "expanded: " + column.iAj()), null);
            }
         } catch (Throwable t) {
            TrackPresets.log("Track presets: expanding the Location column", t);
         }
      });
   }

   /**
    * The Tracks view was just chosen: the Location tree opens at Track Presets, its path expanded (the
    * column's own expansion state, kept with the column) and the node selected, which makes the result
    * follow that location.
    */
   private static void openPresets(Eg column, KI presets) {
      try {
         tH expansion = column.dvk();                 // two sets: expanded (MRY adds, Hnt removes) and collapsed (FzB adds, IwV removes),
         for (DZ node = presets; node != null && node != column.MRY; node = node.qm()) {   // as the tree view's expand (emX.TMF) and collapse (emX.lYc) use them
            expansion.IwV(node);                       // not collapsed
            expansion.MRY(node);                       // expanded
         }
         if (column.Nnn() != presets) {
            column.MRY(presets);                       // selected
         }
         for (Object o : column.MRY.hbP()) {          // the Collections node expanded too
            if (o instanceof DZ node && "Collections".equalsIgnoreCase(String.valueOf(node.wGc()))) {
               expansion.IwV(node);
               expansion.MRY(node);
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: opening the Location tree at Track Presets", t);
      }
   }

   private static volatile int UPDATES_LOGGED;
   private static boolean IN_COLUMN_UPDATE;              // UI thread only

   /** The "Track Presets" node of a tree: a child of a library node. */
   private static KI presetsTree(KI root) {
      if (root == null) {
         return null;
      }
      String name = folder().getName();
      for (Object o : root.hbP()) {
         if (o instanceof KI lib) {
            DZ node = lib.UNj(name);
            if (node instanceof KI tree) {
               return tree;
            }
         }
      }
      return null;
   }

   private static String summary(KI tree) {
      StringBuilder sb = new StringBuilder(tree.wGc()).append('(').append(tree.iHb()).append("): ");
      for (Object o : tree.hbP()) {
         if (o instanceof DZ node) {
            sb.append(node.wGc()).append('(').append(node.iHb()).append(") ");
         }
      }
      return sb.toString();
   }

   private static int addFolderNodes(EX library, KI tree, File dir, int depth) {
      int added = 0;
      for (File sub : subfolders(dir)) {
         DZ node = tree.UNj(sub.getName());
         if (node == null) {
            node = library.cfM(null, tree, depth, sub.getName());   // a folder node, added to the tree
            added++;
         }
         if (node instanceof KI subTree && depth < 4) {
            added += addFolderNodes(library, subTree, sub, depth + 1);
         }
      }
      return added;
   }

   private static final java.util.Set<String> NOTED = java.util.concurrent.ConcurrentHashMap.newKeySet();

   /** One log line per distinct problem, for code Bitwig calls often (matchers, callbacks). */
   static void once(String what, Throwable t) {
      if (NOTED.add("once:" + what)) {
         TrackPresets.log("Track presets: " + what, t);
      }
   }

   private static void note(String what) {
      if (NOTED.add(what)) {
         TrackPresets.log("Track presets: Location tree: " + what, null);
      }
   }

   /** Every preset file under Track Presets, sub-folders included (.previous left out), sorted by path. */
   static File[] presets() {
      List<File> all = new ArrayList<>();
      File root = folder();
      collectPresets(root, all, 0);
      java.util.Map<File, String> keys = new java.util.HashMap<>();
      for (File f : all) {
         keys.put(f, relativeTitle(f, root).toLowerCase(Locale.ROOT));
      }
      all.sort(Comparator.comparing(keys::get));
      return all.toArray(new File[0]);
   }

   private static void collectPresets(File dir, List<File> out, int depth) {
      File[] entries = dir.listFiles();
      if (entries == null) {
         return;
      }
      for (File f : entries) {
         if (f.isFile() && f.getName().toLowerCase(Locale.ROOT).endsWith(EXT)) {
            out.add(f);
         } else if (f.isDirectory() && !f.getName().startsWith(".") && depth < 4) {
            collectPresets(f, out, depth + 1);
         }
      }
   }

   /** The preset's name, with its folder inside Track Presets in front ("drums \u203a kick"). */
   static String title(File f) {
      return relativeTitle(f);
   }

   private static String relativeTitle(File f) {
      return relativeTitle(f, folder());
   }

   private static String relativeTitle(File f, File root) {
      String n = f.getName();
      String name = n.substring(0, n.length() - EXT.length());
      String rootPath = root.getAbsolutePath();
      String parent = f.getParentFile() == null ? "" : f.getParentFile().getAbsolutePath();
      if (parent.length() > rootPath.length() && parent.startsWith(rootPath)) {
         return parent.substring(rootPath.length() + 1).replace(File.separatorChar, '/').replace("/", " \u203a ") + " \u203a " + name;
      }
      return name;
   }

   private static void openFolder() {
      try {
         File dir = folder();
         dir.mkdirs();
         new ProcessBuilder(TrackPresets.fileManager(), dir.getAbsolutePath()).start();
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not open " + folder(), t);
      }
   }

   // ------------------------------------------------------------------ the Tracks button

   private static final java.util.Set<Object> PINNED = java.util.Collections.newSetFromMap(
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>()));
   private static volatile java.lang.ref.WeakReference<YO> mainPalette = new java.lang.ref.WeakReference<>(null);

   /**
    * A browser's sidebar buttons (quick sources) were asked for: Tracks goes on the main browser's, every session
    * (Bitwig drops buttons it doesn't know when it starts without this mod), unless it's hidden from the menu.
    * A popup browser's sidebar never gets it.
    */
   static void ensurePinned(YO p, boolean main) {
      try {
         if (p == null) {
            return;
         }
         if (main) {
            mainPalette = new java.lang.ref.WeakReference<>(p);
         }
         if (!PINNED.add(p)) {
            return;
         }
         int at = p.cfM((Wl)SOURCE);
         if (main) {
            if (TrackPresets.buttonShown() && at < 0) {
               p.cfM(YS.cfM(SOURCE), p.tp2());   // pin it at the end
            }
         } else if (at >= 0 && !newTrackPopupOn()) {
            p.MRY((Wl)SOURCE);   // popups only get it while a new track's browser is open (popupOpening)
         }
      } catch (Throwable t) {
         TrackPresets.log("Could not pin the Tracks button", t);
      }
   }

   /** The browser's right-click menu: the Tracks button toggles, then the track preset entries. */
   static void browserMenu(dKW menu, cFm owner, List<?> items) {
      browserMenu(menu);
      try {
         presetItemsMenu(menu, owner, items);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: browser menu entries", t);
      }
   }

   // ------------------------------------------------------------------ folders

   /**
    * Right-click on track presets in the browser: Move to Folder, with the Track Presets folder, each of
    * its sub-folders, New Folder… (Bitwig's name prompt; the selected presets move into it) and Open Track
    * Presets Folder. Favourites and collections are left to Bitwig's own row in the file-info pane.
    */
   static void presetItemsMenu(dKW menu, cFm owner, List<?> items) {
      List<CH> presets = presetFiles(items);
      if (presets.isEmpty() || presets.size() != items.size()) {
         return;
      }
      menu.ELS();
      File dir = folder();
      dKW move = menu.Hnt("Move to Folder");
      move.cfM("Track Presets", () -> moveAll(presets, dir));
      List<File> dirs = new ArrayList<>();
      List<String> labels = new ArrayList<>();
      collectFolders(dir, "", 1, dirs, labels);
      if (!dirs.isEmpty()) {
         move.ELS();
         for (int i = 0; i < dirs.size(); i++) {
            File sub = dirs.get(i);
            move.cfM(labels.get(i), () -> moveAll(presets, sub));
         }
      }
      move.ELS();
      move.cfM("New Folder\u2026", () -> promptName(owner, "New Folder", "", name -> moveAll(presets, new File(dir, name))));
      move.cfM("Open Track Presets Folder", NocTracks::openFolder);
   }

   /**
    * Bitwig's name prompt, as Create Collection uses it: a title, one text field, OK and Cancel. `ok` runs
    * with the cleaned name; an empty or invalid name keeps the dialog open.
    */
   static void promptName(dve owner, String title, String initial, java.util.function.Consumer<String> ok) {
      try {
         promptNameUnguarded(owner, title, initial, ok);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: " + title + " prompt", t);
      }
   }

   private static void promptNameUnguarded(dve owner, String title, String initial, java.util.function.Consumer<String> ok) {
      dtX dialog = dtX.ycx();
      dialog.MJ(title);
      dialog.BDm(true);
      dialog.jFL(true);
      ecV field = ecV.bB();                         // the text field
      field.E3(initial);
      field.TMF(40);                               // its width (as Bitwig's text prompts set it)
      field.xlY().Hnt(event -> dialog.ke_());      // Enter in the field: the OK button
      dWO grid = dWO.xcy();                        // a label and the field, side by side
      grid.AVR().IwV(10);
      grid.SI().IwV(10);
      grid.cfM(dut.UNj("Name:"), 0, 0);
      grid.cfM(field, 1, 0);
      dialog.IwV(grid);                            // the dialog's content
      dialog.Hnt(field);                           // keyboard focus
      dialog.cfM((doG) (handle, button) -> {
         try {
            if (button == dtY.MRY.ordinal()) {    // Cancel
               return true;
            }
            String raw = String.valueOf(field.VpW()).strip();
            String name = clean(raw);
            if (raw.isEmpty() || name.isEmpty() || name.startsWith(".") || !pYi.iHb(name)) {   // iHb: a usable file name; "." would be hidden
               return false;
            }
            ok.accept(name);
         } catch (Throwable t) {
            TrackPresets.log("Track presets: " + title, t);
         }
         return true;                               // the dialog closes either way
      });
      dialog.FzB(owner);
   }

   // ------------------------------------------------------------------ the file info pane

   /**
    * The expanded file-info pane (cEk builds it as a group of rows, once per pane). Bitwig's own rows each
    * sit in a holder (dWr) that re-creates its row whenever the pane's file changes (JR.vpw() fires), and
    * the pane ends with an expanding filler (JJY()) that takes the spare height. The rows for a track preset
    * are built the same way, one holder each, inserted before that filler: Bitwig's favourite star and
    * collection badges, then the preview (Track, Devices as a stack of chips, Modulators, Content, Saved).
    * A row that does not apply to the file the pane shows is an empty box.
    */
   static dWb pane(dWb group, JR info) {
      if (group == null || info == null) {
         return group;
      }
      try {
         int n = group.Wby();
         int at = n > 0 ? n - 1 : n;               // before Bitwig's end filler
         for (int k = 0; k < PREVIEW_ROWS; k++) {
            final int row = k;
            dWr holder = dWr.LzO();
            holder.cfM((dJV) ignored -> presetRow(info, row));
            dns.cfM(holder.QOl(), info.vpw());    // re-create on a new selection, as Bitwig's rows do
            holder.a_(kn.cfM());                   // sized as Bitwig's own row holders
            group.IwV(holder, at++);
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: file info pane", t);
      }
      return group;
   }

   private static final int PREVIEW_ROWS = 6;

   /**
    * A preview row built as Bitwig builds its LOCATION and COLLECTIONS rows: the pane's small-caps label
    * (cEk.cfM(String)) over the value text (cEk.cfM(Object)), 3 px apart, nothing else. The pane's other
    * row factory, cEk.cfM(String, Object, boolean), puts an expanding filler between label and value,
    * which takes the pane's spare height and spreads the rows apart.
    */
   private static dve previewRow(String label, String value) {
      return previewRow(label, cEk.cfM((Object) value));
   }

   private static dve previewRow(String label, dve value) {
      return dWb.MRY(3, cEk.cfM(label), value);
   }

   /**
    * Row k of the preview for the file the pane shows now: 0 the star and collection badges, 1 Track,
    * 2 Devices, 3 Modulators, 4 Content, 5 Saved. An empty box for a row that does not apply, and for
    * anything but a track preset.
    */
   static dve presetRow(JR info, int k) {
      try {
         CH file = info.lYc();                      // the selected file
         if (file == null || !isPresetFile(file.Grk())) {
            return dWb.ELS();
         }
         if (k == 0) {
            // the star and collection badges: Bitwig's own COLLECTIONS row already shows them for a track
            // preset (at the pane's end), so a second one isn't added
            return dWb.ELS();
         }
         PresetInfo p = PresetInfo.read(file.Grk());
         if (p == null) {
            return dWb.ELS();
         }
         switch (k) {
            case 1:
               return p.track.isEmpty() ? dWb.ELS() : previewRow("Track", p.track);
            case 2:
               return previewRow("Devices", DeviceChain.widget(p.devices));
            case 3:
               return p.modulators.isEmpty() ? dWb.ELS() : previewRow("Modulators", listing(p.modulators, 12));
            case 4:
               String content = p.clips == 0 ? "no clips" : p.clips == 1 ? "1 clip" : p.clips + " clips";
               if (p.notes > 0) {
                  content += ", " + p.notes + (p.notes == 1 ? " note" : " notes");
               }
               return previewRow("Content", content);
            case 5:
               return previewRow("Saved", new java.text.SimpleDateFormat("d MMM yyyy HH:mm").format(new java.util.Date(p.modified))
                  + ", " + (p.size < 1048576 ? (p.size + 1023) / 1024 + " KB" : String.format(Locale.ROOT, "%.1f MB", p.size / 1048576.0)));
            default:
               return dWb.ELS();
         }
      } catch (Throwable t) {
         once("file info preview row " + k, t);
         return dWb.ELS();
      }
   }

   /** "a, b, c" with at most `max` entries, then "+N more". */
   private static String listing(List<String> items, int max) {
      if (items.size() <= max) {
         return String.join(", ", items);
      }
      return String.join(", ", items.subList(0, max)) + " +" + (items.size() - max) + " more";
   }

   /**
    * Hook at the end of cDj.cfM(wt, dWb), a result row's trailing arrow: in the Tracks view a preset row
    * keeps none. Bitwig's own arrow (the presets of a device) does not apply to a file, and the Projects in
    * Browser mod's "Show project contents" arrow (added in the same call) would replace the results with
    * the preset's tracks with no way back in this view: its way back is a Project filter chip that only
    * Bitwig's own sources carry. The file-info preview shows what the preset holds.
    */
   static void resultRowArrow(cDj owner, wt result, dWb row) {
      try {
         Jp session = owner.bB();
         if (session == null || session.Scv() != SOURCE) {
            return;
         }
         z2y path = result.tp2();
         File f = path == null ? null : path.cfM();
         if (f == null || !isPresetFile(f)) {
            return;
         }
         for (Object o : new ArrayList<>(enQ.MRY(row, dAa.class))) {   // the row's buttons: the arrow(s)
            row.MJ((dve) o);                       // dvW.MJ(dve): remove a child (HL adds one)
         }
      } catch (Throwable t) {
         once("result row arrow", t);
      }
   }

   /**
    * The Projects in Browser mod (if installed) can replace a browser panel's results with one project's
    * tracks; that state outlives a switch of source, so the Tracks view would show those tracks with no
    * way back. Its own exit is called when the Tracks view is chosen. Nothing happens without that mod.
    */
   static void leaveProjectDrill(Jp session) {
      try {
         Class<?> drill = Class.forName("ProjectDrill", false, NocTracks.class.getClassLoader());
         drill.getMethod("exitProject", Jp.class).invoke(null, session);
      } catch (ClassNotFoundException | NoSuchMethodException | NoClassDefFoundError ignored) {
         // the mod is not installed, or not reachable from here
      } catch (Throwable t) {
         TrackPresets.log("Track presets: leaving the project drill", t);
      }
   }

   /**
    * A track preset Bitwig was about to open as a project (a double-click in the browser, Enter, File > Open):
    * its tracks are added at the end of the project the main window shows. False for any other file, or with
    * no project to add to (it then opens as Bitwig would open it).
    */
   static boolean openAsPreset(File f) {
      if (f == null || !isPresetFile(f)) {
         return false;
      }
      Object shown = null;
      try {
         shown = CHR.Grk().SQN().Dah().mtS();   // the project the main window shows
      } catch (Throwable ignored) {
      }
      if (!(shown instanceof g2L project)) {
         TrackPresets.log("Track presets: " + f.getName() + " opened, but no project to add it to ("
            + (shown == null ? "none" : shown.getClass().getName()) + "): opening it as a project", null);
         return false;
      }
      TrackPresets.log("Track presets: adding \"" + f.getName() + "\" at the end (opened from the browser)", null);
      load(f, null, project);
      return true;
   }

   /** The selected browser results that are track preset files (CH: a file in the library). */
   static List<CH> presetFiles(List<?> items) {
      List<CH> out = new ArrayList<>();
      if (items != null) {
         for (Object o : items) {
            if (o instanceof CH ch && isPresetFile(ch.Grk())) {   // Grk: the file on disk
               out.add(ch);
            }
         }
      }
      return out;
   }

   /** A .bwproject under a "Track Presets" folder (not one kept in .previous). */
   static boolean isPresetFile(File f) {
      if (f == null || !f.getName().toLowerCase(Locale.ROOT).endsWith(EXT)) {
         return false;
      }
      String p = ("/" + f.getPath()).replace('\\', '/').toLowerCase(Locale.ROOT);
      return p.contains("/track presets/") && !p.contains("/.previous/");
   }

   /** Moves the presets into `target` (a folder inside Track Presets); Bitwig's library watcher re-indexes them. */
   static void moveAll(List<CH> presets, File target) {
      try {
         List<File> files = new ArrayList<>();
         for (CH ch : presets) {
            File src = ch.Grk();
            if (src != null) {
               files.add(src);
            }
         }
         moveFiles(files, target);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: move to " + target, t);
      }
   }

   /** Moves preset files into a folder (the library watcher re-lists them); a name already there is left alone. */
   static void moveFiles(List<File> files, File target) {
      try {
         target.mkdirs();
         for (File src : files) {
            if (src == null || !src.isFile()) {
               continue;
            }
            File dst = new File(target, src.getName());
            if (dst.equals(src)) {
               continue;
            }
            if (dst.exists()) {
               TrackPresets.log("Track presets: not moved, \"" + dst.getName() + "\" already exists in " + target, null);
               continue;
            }
            try {
               java.nio.file.Files.move(src.toPath(), dst.toPath());
               TrackPresets.log("Track presets: moved \"" + src.getName() + "\" to " + target, null);
            } catch (Throwable t) {
               TrackPresets.log("Track presets: could not move \"" + src.getName() + "\" to " + target, t);
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not move", t);
      }
   }


   /** Show or hide the Tracks button (the browser's right-click menu). */
   static void browserMenu(dKW menu) {
      boolean popup = TrackPresets.newTrackPopup();
      menu.cfM((popup ? "✓ " : "    ") + "Track Presets in New Track Browser", () -> TrackPresets.setNewTrackPopup(!popup));
      boolean shown = TrackPresets.buttonShown();
      menu.cfM((shown ? "Hide" : "Show") + " Tracks Button", () -> {
         TrackPresets.setButtonShown(!shown);
         try {
            YO p = mainPalette.get();
            if (p != null) {
               if (shown) {
                  p.MRY((Wl)SOURCE);                          // unpin it
               } else if (p.cfM((Wl)SOURCE) < 0) {
                  p.cfM(YS.cfM(SOURCE), p.tp2());           // pin it at the end
               }
            }
         } catch (Throwable t) {
            TrackPresets.log("Could not change the sidebar", t);
         }
      });
   }

   /**
    * The browser switched to Tracks: focus and expand its Location column, the folder tree of the Track
    * Presets folder (Bitwig's browser lists files; folders live in that column, collapsed into the filter
    * strip until expanded, as its own Focus Location Column action does with DC.ejd()).
    */
   static void sourceChosen(Jp session) {
      try {
         Wl now = session.Scv();
         if (now != SOURCE) {
            return;
         }
         OPEN_PRESETS = true;                         // the Location tree opens at Track Presets once built
         leaveProjectDrill(session);                  // a project opened in another view would show instead of the presets
         openLocation(session, now, 0);
      } catch (Throwable t) {
         TrackPresets.log("source chosen", t);
      }
   }

   /**
    * Focuses and expands the Tracks view's Location column. The first time the browser shows the view, the
    * column may not be built yet when the source is chosen, so it is tried again a few times.
    */
   private static void openLocation(Jp session, Wl now, int attempt) {
      Fq.cfM(() -> {
         boolean done = false;
         try {
            if (session.Scv() != now) {
               return;   // another view was chosen meanwhile
            }
            now.MRY(session);                 // focus the source's own column (Location)
            DC column = now.cfM(session);     // that column
            if (column != null) {
               if (!column.iAj()) {           // iAj: expanded?
                  column.ejd();               // expand it: the folder tree
               }
               done = column.iAj();
            }
         } catch (Throwable t) {
            TrackPresets.log("Could not open the Location column", t);
            done = true;
         }
         if (!done && attempt < 5) {
            TIMER.schedule(new java.util.TimerTask() {
               @Override
               public void run() {
                  openLocation(session, now, attempt + 1);
               }
            }, 150L * (attempt + 1));
         }
      });
   }

   // ------------------------------------------------------------------ projects: track presets only

   /** The browser's query, with projects (which the main browser now lists) kept to track presets. */
   static M22 presetsOnly(M22 query) {
      return query == null || query instanceof PresetsQuery ? query : new PresetsQuery(query);
   }

   static final class PresetsQuery extends M22 {
      final M22 inner;

      PresetsQuery(M22 inner) {
         this.inner = inner;
      }

      @Override
      public nCp cfM(pAe cursor, Ihc context) {
         nCp m = inner.cfM(cursor, context);
         if (m == null || !(cursor instanceof Nv)) {   // Nv: a project in the browser
            return m;
         }
         return new PresetMatch(m, cursor);
      }

      @Override
      public void a_(gJi out) {
         inner.a_(out);
      }

      @Override
      public boolean cfM(M22 other) {
         return other instanceof PresetsQuery q && inner.equals(q.inner);   // not inner.cfM(q.inner): M22.cfM(M22) casts to its own class (crashed 6.1.7)
      }

      @Override
      public int MRY() {
         return inner.MRY();
      }

      @Override
      public void cfM(List list) {
         inner.cfM(list);
      }

      @Override
      public java.util.Set cfM(flj kind) {
         return inner.cfM(kind);
      }
   }

   /** The original matcher, judged per file: a project matches only when it's a track preset. */
   static final class PresetMatch extends nCp {
      private final nCp inner;
      private final pAe cursor;

      PresetMatch(nCp inner, pAe cursor) {
         this.inner = inner;
         this.cursor = cursor;
      }

      @Override
      public void cfM() {
         inner.cfM();
      }

      @Override
      public INH cfM(INH parent) {
         INH s = inner.UNj();   // enter the directory in the original matcher
         return s == INH.cfM ? INH.MRY : s;
      }

      @Override
      public void Hnt() {
         inner.hUR();           // leave the directory in the original matcher
      }

      @Override
      public boolean MRY() {
         try {
            return inner.IwV() && isPreset(cursor);
         } catch (Throwable t) {
            once("matching a project item", t);
            return false;
         }
      }
   }

   // ------------------------------------------------------------------ the new-track popup browser

   /** The insertion point of the popup browser that's open now, when it's an empty track's (else null). */
   private static volatile aXs newTrack;
   /** The kind set (and sidebar) that popup uses. */
   private static volatile Object newTrackKinds;

   static boolean newTrackPopupOn() {
      return TrackPresets.newTrackPopup();
   }

   static boolean isNewTrackKinds(Object kinds) {
      return kinds != null && kinds == newTrackKinds && newTrack != null;
   }

   /** True for the browser that opens on a new, empty instrument or audio track. */
   private static boolean emptyTrack(aXs target) {
      try {
         if (!(target instanceof aXU u)) {
            return false;
         }
         aXt mode = u.LaE();   // what is being added: an empty track's first device has its own modes
         return mode == aXt.cfM || mode == aXt.MRY;
      } catch (Throwable t) {
         return false;
      }
   }

   /** True when the popup browser is for a brand-new track ("+" under the tracks; aXX makes that track). */
   private static boolean newTrackPopup(aXK where, aXs target) {
      return where instanceof aXX && target instanceof aXC && emptyTrack(target);
   }

   static void popupOpening(aXK where, aXs target) {
      try {
         boolean mine = newTrackPopupOn() && newTrackPopup(where, target);
         cEv kinds = target == null ? null : target.IwV();   // the popup's kind set (it has its own sidebar)
         TrackPresets.log("Popup browser for " + (where == null ? "nothing" : where.getClass().getName())
            + " -> " + (target == null ? "nothing" : target.getClass().getName())
            + (mine ? " (a new track: Tracks button shown)" : ""), null);
         newTrack = mine ? target : null;
         newTrackKinds = mine ? kinds : null;
         pendingPreset = null;
         pendingProject = null;
         if (kinds == null) {
            return;
         }
         YO palette = kinds.lYc();   // that popup's sidebar buttons
         int at = palette.cfM((Wl)SOURCE);
         if (mine && at < 0) {
            palette.cfM(YS.cfM(SOURCE), palette.tp2());
         } else if (!mine && at >= 0) {
            palette.MRY((Wl)SOURCE);
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: popup browser", t);
      }
   }

   /** The track preset picked in the new track's browser (added on OK), and the project it goes into. */
   private static volatile File pendingPreset;
   private static volatile g2L pendingProject;

   private static File presetFile(z2y[] files) {
      try {
         if (files == null || files.length != 1 || files[0] == null) {
            return null;
         }
         File f = files[0].cfM();
         String p = f == null ? "" : f.getPath().replace('\\', '/').toLowerCase(Locale.ROOT);
         return p.endsWith(EXT) && p.contains("track presets/") && !p.contains("/.previous/") ? f : null;
      } catch (Throwable t) {
         return null;
      }
   }

   /** Bitwig loads the picked item into the new track for a preview: remember a track preset for OK. */
   static void previewing(z2y[] files, g2L project) {
      if (newTrack == null) {
         return;
      }
      File f = presetFile(files);
      pendingPreset = f;
      pendingProject = f == null ? null : project;
      if (f != null) {
         TrackPresets.log("New track browser: picked " + f.getName(), null);
      }
   }

   static boolean previewIsPreset(z2y[] files) {
      return newTrack != null && presetFile(files) != null;
   }

   /**
    * OK in the new track's browser with a track preset picked: the browser is cancelled instead (so Bitwig
    * takes its new, empty track away again, as it does on Cancel) and the preset's tracks go where it was.
    */
   static void popupOk(aXu popup) {
      File file = pendingPreset;
      aXs target = newTrack;
      newTrack = null;
      newTrackKinds = null;
      pendingPreset = null;
      pendingProject = null;
      if (target == null) {
         return;
      }
      TrackPresets.log("New track browser OK" + (file == null ? "" : " with " + file.getName()), null);
      if (file == null) {
         return;   // a device or anything else: Bitwig adds it as usual
      }
      try {
         if (popup.lYc() != target || !(target instanceof aXC c)) {
            TrackPresets.log("New track browser: not the popup it was opened for, left alone", null);
            return;
         }
         Object track = c.qoU().K_();   // the new, empty track (its device chain's owner)
         g2L into = document(track);
         if (into == null) {
            TrackPresets.log("New track browser: can't find the project of the new track", null);
            return;
         }
         popup.wGc();                   // cancel: Bitwig removes the empty track when the popup closes
         load(file, track, into, true); // the preset's tracks go in just above it, so they end up in its place
      } catch (Throwable t) {
         TrackPresets.log("New track browser: could not add " + file.getName(), t);
      }
   }

   static void popupClosed(String how) {
      if (newTrack != null) {
         TrackPresets.log("New track browser " + how, null);
      }
      newTrack = null;
      newTrackKinds = null;
      pendingPreset = null;
      pendingProject = null;
   }
}
