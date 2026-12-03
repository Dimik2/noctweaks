package io.github.noctaur.trackpresets;

import bitwig.obf.*;
import bml.api.Arg;
import bml.api.At;
import bml.api.Hook;
import bml.api.Return;
import bml.api.This;
import com.bitwig.flt.document.core.master.IbI;                          // what a dropped browser item is added to
import com.bitwig.flt.document.core.master.zwV;                         // what a dropped browser item becomes
import com.bitwig.flt.document.core.master.g2L;                          // a loaded project (a dropped preset)
import com.bitwig.flt.document.core.master.IG1;                          // the tracks a drop adds
import com.bitwig.flt.document.core.master.ruS;                          // a list of tracks (project or group)
import com.bitwig.flt.document.core.master.cen;                          // Bitwig loading files into a place
import com.bitwig.flt.document.core.iface.clipboard.FileSystemInsertionPoint;                 // the browser panel's drop target
import com.bitwig.flt.document.core.iface.clipboard.application.ApplicationInsertionPoint;     // the window's drop target
import com.bitwig.flt.document.core.iface.clipboard.document.OpenDocumentInsertionPoint;      // the project tabs' drop target
import com.bitwig.base.io.z2y;                                          // a library file (path + sub-item)
import com.bitwig.flt.document.core.master.MUF;                          // how a project is opened
import com.bitwig.flt.app.TL;                                           // the application (opens documents)
import com.bitwig.flt.app.Ac;                                           // loading a project file
import com.bitwig.base.async.oRV;                                       // a completion callback

import java.util.List;

/**
 * Every hook of Track Presets. The logic is in NocTracks.
 *
 * Some hooks share a method with the Browser mod (the sidebar button's label, the browser's menu): each mod
 * handles only its own button, so they work alone or together.
 */
public final class TrackPresetsHooks {
   private TrackPresetsHooks() {
   }

   private static final ThreadLocal<Object> NODE = new ThreadLocal<>();     // entry -> return, one method at a time
   private static final ThreadLocal<Object[]> ARGS = new ThreadLocal<>();

   private static Object take() {
      Object o = NODE.get();
      NODE.remove();
      return o;
   }

   // ================================================================== the Tracks button

   /** The list of browser sources (sidebar buttons); its constructor adds Bitwig's. Add Tracks after them. */
   @Hook(target = Vv.class, method = "<init>", at = At.BEFORE_RETURN, id = "sources")
   public static void sources(@This Vv list) {
      try {
         list.cfM(NocTracks.source()); // add a source
      } catch (Throwable t) {
         TrackPresets.log("could not add the Tracks button", t);
      }
   }

   /** A sidebar button's label (Bitwig has no translation for ours). */
   @Hook(target = xJ.class, method = "cfM(LWyZ;)Ljava/lang/String;", at = At.ENTRY, id = "label-entry")
   public static void labelEntry(@This xJ button) {
      NODE.set(button);
   }

   @Hook(target = xJ.class, method = "cfM(LWyZ;)Ljava/lang/String;", at = At.WRAP_RETURN, id = "label")
   public static String label(@Return String bitwig) {
      try {
         Object b = take();
         return b instanceof xJ g && g.Hnt == NocTracks.SOURCE ? "Tracks" : bitwig; // Hnt: the button's source
      } catch (Throwable t) {
         return bitwig;
      }
   }

   /** The sidebar's pinned buttons (quick sources) of one browser. */
   private static final ThreadLocal<Object> PIN_OWNER = new ThreadLocal<>();

   @Hook(target = cBh.class, method = "lYc()LYO;", at = At.ENTRY, id = "pin-entry")
   public static void pinEntry(@This cBh browser) {
      PIN_OWNER.set(browser);
   }

   /** Tracks goes on the main browser's sidebar only (cBj); the popup browsers keep their own buttons. */
   @Hook(target = cBh.class, method = "lYc()LYO;", at = At.WRAP_RETURN, id = "pin")
   public static Object pin(@Return YO pinned) {
      try {
         Object owner = PIN_OWNER.get();
         PIN_OWNER.remove();
         NocTracks.ensurePinned(pinned, owner instanceof cBj);
         return pinned;
      } catch (Throwable t) {
         TrackPresets.log("pin", t);
      }
      return pinned;
   }

   /** A browser session switches to another sidebar button: Tracks opens on its Location column. */
   @Hook(target = Jp.class, method = "cfM(LWl;Z)V", at = At.BEFORE_RETURN, allReturns = true, id = "source-chosen")
   public static void sourceChosen(@This Jp session) {
      NocTracks.sourceChosen(session);
   }

   /**
    * The browser's right-click menu (cFm: the browser's menu owner; the list: the selected results, wt
    * files): Show Tracks Button, and for track presets the Collections and folder entries.
    */
   private static final ThreadLocal<Object[]> BROWSER_MENU = new ThreadLocal<>();

   @Hook(target = cFm.class, method = "cfM(LdKW;Ljava/util/List;)V", at = At.ENTRY, id = "browser-menu-args")
   public static void browserMenuArgs(@This cFm owner, @Arg(0) dKW menu, @Arg(1) List items) {
      BROWSER_MENU.set(new Object[]{owner, menu, items});
   }

   @Hook(target = cFm.class, method = "cfM(LdKW;Ljava/util/List;)V", at = At.BEFORE_RETURN, id = "browser-menu")
   public static void browserMenu() {
      Object[] a = BROWSER_MENU.get();
      BROWSER_MENU.remove();
      try {
         if (a != null && a[1] instanceof dKW menu) {
            NocTracks.browserMenu(menu, (cFm) a[0], (List<?>) a[2]);
         }
      } catch (Throwable t) {
         TrackPresets.log("browser menu", t);
      }
   }

   // ================================================================== the Location column

   /**
    * FE.hT_(): the Location column finishing its tree after walking every result (H2K resets, RDJ adds one
    * result's folder path, hT_ prunes and merges into the shown tree). Before that, the empty sub-folders of
    * Track Presets are added, so a new folder shows before anything is in it. Only folders without presets
    * are added here: every folder with presets is already in the tree, built by Bitwig's own pass, whose
    * counts are right (nodes added during the pass, as before dev.21, kept stale counts).
    */
   @Hook(target = FE.class, method = "hT_()V", at = At.ENTRY, id = "location-tree-folders")
   public static void locationTreeFolders(@This FE column) {
      try {
         NocTracks.locationFolders(column);
      } catch (Throwable t) {
         TrackPresets.log("location tree folders", t);
      }
   }

   /**
    * DC.MJs(): a column finishing an update (the rebuilt tree is pruned and merged into the shown one only
    * when the column is marked for it). The Tracks view's Location column gets its empty folders back if an
    * update lost them. See NocTracks.columnUpdated.
    */
   @Hook(target = DC.class, method = "MJs()V", at = At.BEFORE_RETURN, id = "column-update")
   public static void columnUpdate(@This DC column) {
      try {
         NocTracks.columnUpdated(column);
      } catch (Throwable t) {
         TrackPresets.log("column update", t);
      }
   }

   /**
    * cDO.cfM(dKW, List): a browser column's right-click menu for the selected rows (tree nodes). On a
    * folder of Track Presets in the Location column (Track Presets itself included): New Folder…, made
    * inside that folder.
    */
   private static final ThreadLocal<Object[]> COLUMN_MENU = new ThreadLocal<>();

   @Hook(target = cDO.class, method = "cfM(LdKW;Ljava/util/List;)V", at = At.ENTRY, id = "column-menu-args")
   public static void columnMenuArgs(@Arg(0) dKW menu, @Arg(1) List items) {
      COLUMN_MENU.set(new Object[]{menu, items});
   }

   @Hook(target = cDO.class, method = "cfM(LdKW;Ljava/util/List;)V", at = At.BEFORE_RETURN, allReturns = true, id = "column-menu")
   public static void columnMenu() {
      Object[] a = COLUMN_MENU.get();
      COLUMN_MENU.remove();
      try {
         if (a != null && a[0] instanceof dKW menu) {
            NocTracks.columnMenu(menu, (List<?>) a[1]);
         }
      } catch (Throwable t) {
         TrackPresets.log("column menu", t);
      }
   }

   /**
    * cDj.cfM(wt, dWb): a result row gets its trailing arrow here (Bitwig's "show presets for" on a device
    * row; the Projects in Browser mod adds its "Show project contents" arrow in the same call). In the
    * Tracks view a preset row gets none: that drill-in replaces the results with the preset's tracks and
    * its way back is a Project filter chip this view does not have. The file-info preview shows the contents.
    */
   private static final ThreadLocal<Object[]> RESULT_ROW = new ThreadLocal<>();

   @Hook(target = cDj.class, method = "cfM(Lwt;LdWb;)V", at = At.ENTRY, id = "result-row-args")
   public static void resultRowArgs(@This cDj owner, @Arg(0) wt result, @Arg(1) dWb row) {
      RESULT_ROW.set(new Object[]{owner, result, row});
   }

   @Hook(target = cDj.class, method = "cfM(Lwt;LdWb;)V", at = At.BEFORE_RETURN, allReturns = true, id = "result-row-arrow")
   public static void resultRowArrow() {
      Object[] a = RESULT_ROW.get();
      RESULT_ROW.remove();
      try {
         if (a != null && a[0] instanceof cDj owner && a[1] instanceof wt result && a[2] instanceof dWb row) {
            NocTracks.resultRowArrow(owner, result, row);
         }
      } catch (Throwable t) {
         TrackPresets.log("result row arrow", t);
      }
   }

   /**
    * Bitwig hides a filter column when the current result holds nothing the column applies to. In the
    * Tracks view that happens the moment an empty folder is chosen in Location: the result is empty, the
    * Location column vanishes, and nothing is left to click. After Bitwig's own refresh of a column's
    * visibility, the Tracks source's Location column is shown again; every other source and column keeps
    * Bitwig's answer. (The call Bitwig makes inside is already replaced by another mod, so the end of the
    * method is hooked rather than that call.)
    */
   @Hook(target = DC.class, method = "x3t()V", at = At.BEFORE_RETURN, id = "location-column-stays")
   public static void locationColumnStays(@This DC column) {
      try {
         NocTracks.columnStays(column);
      } catch (Throwable t) {
         TrackPresets.log("location column stays", t);
      }
   }

   // ================================================================== dropping presets onto folders

   /**
    * emX.MRY(double, double, eob): a tree view asked for the drag session that takes a drag at a point (on
    * entering it, and on every move). The Location column's rows are such a view; over a folder row, with
    * track presets dragged, the mod's own session comes first: dropping moves them into that folder. The
    * point is primitive, so it is noted at entry (WRAP_RETURN takes objects only); the method returns from
    * two places, so the wrap sees every return. See FolderDrop.
    */
   private static final ThreadLocal<Object[]> TREE_DRAG = new ThreadLocal<>();

   @Hook(target = emX.class, method = "MRY(DDLeob;)LdIW;", at = At.ENTRY, id = "tree-drag-args")
   public static void treeDragArgs(@This emX tree, @Arg(0) double x, @Arg(1) double y, @Arg(2) eob data) {
      TREE_DRAG.set(new Object[]{tree, x, y, data});
   }

   @Hook(target = emX.class, method = "MRY(DDLeob;)LdIW;", at = At.WRAP_RETURN, allReturns = true, id = "tree-drag-target")
   public static dIW treeDragTarget(@Return dIW original) {
      Object[] a = TREE_DRAG.get();
      TREE_DRAG.remove();
      try {
         if (a != null && a[0] instanceof emX tree && a[3] instanceof eob data) {
            return FolderDrop.session(tree, (Double) a[1], (Double) a[2], data, original);
         }
      } catch (Throwable t) {
         TrackPresets.log("tree drag target", t);
      }
      return original;
   }

   /**
    * The actions of Bitwig's drop targets that open a dropped project file as a project: the browser
    * panel's (FileSystemInsertionPoint, in its form without a folder of its own), the window's
    * (ApplicationInsertionPoint) and the project tabs' (OpenDocumentInsertionPoint). A track preset
    * dragged out of the results and let go over one of them (a drag given up) would open as a project
    * ("Project folder needed"). With track presets carried there is no action: the drop shows as not
    * allowed and does nothing. Dropping a preset onto a folder row (FolderDrop) or onto the arranger
    * (a new track) goes through other targets and is unchanged.
    */
   @Hook(target = FileSystemInsertionPoint.class, method = "MRY(LqIC;LXuI;)Lj2e;", at = At.WRAP_RETURN, allReturns = true, id = "panel-drop-of-presets")
   public static j2e panelDropOfPresets(@Return j2e action, @This FileSystemInsertionPoint target, @Arg(0) qIC source) {
      try {
         if (action != null && target.E3() == null && FolderDrop.carriesPresets(source)) {
            return null;
         }
      } catch (Throwable t) {
         TrackPresets.log("panel drop of presets", t);
      }
      return action;
   }

   @Hook(target = ApplicationInsertionPoint.class, method = "MRY(LqIC;LXuI;)Lj2e;", at = At.WRAP_RETURN, allReturns = true, id = "window-drop-of-presets")
   public static j2e windowDropOfPresets(@Return j2e action, @Arg(0) qIC source) {
      try {
         if (action != null && FolderDrop.carriesPresets(source)) {
            return null;
         }
      } catch (Throwable t) {
         TrackPresets.log("window drop of presets", t);
      }
      return action;
   }

   @Hook(target = OpenDocumentInsertionPoint.class, method = "MRY(LqIC;LXuI;)Lj2e;", at = At.WRAP_RETURN, allReturns = true, id = "tabs-drop-of-presets")
   public static j2e tabsDropOfPresets(@Return j2e action, @Arg(0) qIC source) {
      try {
         if (action != null && FolderDrop.carriesPresets(source)) {
            return null;
         }
      } catch (Throwable t) {
         TrackPresets.log("tabs drop of presets", t);
      }
      return action;
   }

   // ================================================================== the file info pane

   /** cEk.cfM(JR, Jp, AWA, boolean): the expanded file-info pane's rows for the selected file (JR). */
   private static final ThreadLocal<Object> FILE_INFO = new ThreadLocal<>();

   @Hook(target = cEk.class, method = "cfM(LJR;LJp;LAWA;Z)LdWb;", at = At.ENTRY, id = "file-info-entry")
   public static void fileInfoEntry(@Arg(0) JR info) {
      FILE_INFO.set(info);
   }

   @Hook(target = cEk.class, method = "cfM(LJR;LJp;LAWA;Z)LdWb;", at = At.WRAP_RETURN, id = "file-info")
   public static Object fileInfo(@Return dWb group) {
      Object info = FILE_INFO.get();
      FILE_INFO.remove();
      try {
         if (info instanceof JR jr) {
            return NocTracks.pane(group, jr);
         }
      } catch (Throwable t) {
         TrackPresets.log("file info pane", t);
      }
      return group;
   }

   /**
    * cEk.cfM(JR, iyP, AWA, boolean): the rows under the pane's header that depend on the file's metadata
    * (Device, Creator, Category, Size... by file type). For a file whose metadata Bitwig has none of it
    * returns a 41 px placeholder (a busy indicator, dHK, in a dpt, w3.hUR tall), which a track preset shows
    * as an empty band between its name and LOCATION. An empty box instead; the preview rows follow.
    */
   private static final ThreadLocal<Object> METADATA_INFO = new ThreadLocal<>();

   // The placeholder is the method's last return, where the arguments' slots are dead (the verifier sees
   // them as empty: an @Arg there fails BML's preparation), so the pane's state is taken at entry.
   @Hook(target = cEk.class, method = "cfM(LJR;Lcom/bitwig/flt/library/metadata/master/iyP;LAWA;Z)Ldve;",
         at = At.ENTRY, id = "file-info-metadata-entry")
   public static void fileInfoMetadataEntry(@Arg(0) JR info) {
      METADATA_INFO.set(info);
   }

   @Hook(target = cEk.class, method = "cfM(LJR;Lcom/bitwig/flt/library/metadata/master/iyP;LAWA;Z)Ldve;",
         at = At.WRAP_RETURN, id = "file-info-metadata")
   public static Object fileInfoMetadata(@Return dve rows) {
      Object state = METADATA_INFO.get();
      METADATA_INFO.remove();
      try {
         if (state instanceof JR info) {
            CH file = info.lYc();                                 // the file the pane shows
            if (file != null && NocTracks.isPresetFile(file.Grk())) {
               return dWb.ELS();
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("file info metadata rows", t);
      }
      return rows;
   }

   // ================================================================== the new-track popup browser

   /**
    * A popup browser is being made for an insertion point. Its aXK can be a lazy one (aXX: a new track) that
    * makes the track the first time it's asked for it, so only the target Bitwig made (aXs) is looked at here.
    */
   @Hook(target = aXu.class, method = "cfM(LJp;LJp;LaXK;LaXs;ZZ)LaXu;", at = At.ENTRY, id = "popup-opening")
   public static void popupOpening(@Arg(2) aXK where, @Arg(3) aXs target) {
      try {
         NocTracks.popupOpening(where, target);
      } catch (Throwable t) {
         TrackPresets.log("popup-opening", t);
      }
   }

   /** The popup's OK (also a double-click on an item). */
   @Hook(target = aXu.class, method = "E3()V", at = At.ENTRY, id = "popup-ok")
   public static void popupOk(@This aXu popup) {
      try {
         NocTracks.popupOk(popup);
      } catch (Throwable t) {
         TrackPresets.log("popup-ok", t);
      }
   }

   /** The popup's Cancel. */
   @Hook(target = aXu.class, method = "wGc()V", at = At.ENTRY, id = "popup-cancel")
   public static void popupCancel(@This aXu popup) {
      try {
         NocTracks.popupClosed("cancelled");
      } catch (Throwable t) {
         TrackPresets.log("popup-cancel", t);
      }
   }

   /** The popup closes (after OK or Cancel, or clicked away). */
   @Hook(target = aXu.class, method = "iHb()V", at = At.ENTRY, id = "popup-closed")
   public static void popupGone(@This aXu popup) {
      try {
         NocTracks.popupClosed("closed");
      } catch (Throwable t) {
         TrackPresets.log("popup-closed", t);
      }
   }

   /**
    * cen: Bitwig loading files into a place (here: the item picked in the new track's browser, previewed on the
    * track). A track preset can't go into a device chain; in the new track's browser it's kept for OK instead.
    */
   @Hook(target = cen.class, method = "cfM()V", at = At.ENTRY, id = "popup-preview")
   public static void popupPreview(@This cen load) {
      try {
         NocTracks.previewing(load.FzB, load.MRY); // FzB: the files; MRY: the project
      } catch (Throwable t) {
         TrackPresets.log("popup-preview", t);
      }
   }

   /**
    * ... and its "File type not supported" message is left out for a track preset there. The load still ends
    * as failed (cfM(String) does both: it ends the load, then shows the message), or the browser waits for it.
    */
   @Hook(target = cen.class, method = "cfM()V", at = At.REPLACE_CALL,
         callOwner = cen.class, call = "cfM(Ljava/lang/String;)V", id = "popup-preview-error")
   public static void popupPreviewError(cen load, String message) {
      if (NocTracks.previewIsPreset(load.FzB)) {
         try {
            load.IwV.cfM(message);   // IwV: the load's result; ends it as failed, without the message
            return;
         } catch (Throwable t) {
            TrackPresets.log("New track browser: could not end the preview quietly", t);
         }
      }
      load.cfM(message);
   }


   /** The browser's final query: the projects the main browser now lists are kept to track presets. */
   @Hook(target = Jp.class, method = "tSS()LM22;", at = At.WRAP_RETURN, id = "presets-only")
   public static Object presetsOnly(@Return M22 query) {
      try {
         return NocTracks.presetsOnly(query);
      } catch (Throwable t) {
         return query;
      }
   }

   // ================================================================== track presets

   /** bju: a track view widget made for a track view model. */
   @Hook(target = big.class, method = "<init>", at = At.BEFORE_RETURN, id = "track-view")
   public static void trackView(@Arg(0) ICh view) {
      try {
         NocTracks.view(view);
      } catch (Throwable t) {
         TrackPresets.log("track view", t);
      }
   }

   /**
    * ra.Gef(): which result kinds a browser lists (a fixed set made in its constructor). The main browser (cCH)
    * also gets projects, so the Tracks button can list track presets (NocFormats keeps only those).
    */
   @Hook(target = qH.class, method = "MRY()Ljava/util/Set;", at = At.ENTRY, id = "browser-kinds-entry")
   public static void browserKindsEntry(@This qH browser) {
      NODE.set(browser);
   }

   @Hook(target = qH.class, method = "MRY()Ljava/util/Set;", at = At.WRAP_RETURN, id = "browser-kinds")
   @SuppressWarnings({"unchecked", "rawtypes"})
   public static Object browserKinds(@Return java.util.Set kinds) {
      Object b = take();
      if (!(b instanceof cBj || NocTracks.isNewTrackKinds(b)) || kinds == null) {
         return kinds;
      }
      try {
         qD[] now = (qD[]) kinds.toArray(new qD[0]);
         qD[] want = NocTracks.kinds(now);
         if (want.length == now.length) {
            return kinds;
         }
         return KINDS.computeIfAbsent(kinds, k -> {
            java.util.Set out = new java.util.HashSet(k);
            out.addAll(java.util.Arrays.asList(want));
            return java.util.Collections.unmodifiableSet(out);
         });
      } catch (Throwable t) {
         TrackPresets.log("track presets: browser kinds", t);
         return kinds;
      }
   }

   private static final java.util.Map<java.util.Set, java.util.Set> KINDS =
      java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());   // content-equal kind sets give the same answer

   /** bnG.beI(dMt, dwF, bju, yAn): the track header right-click menu. */
   @Hook(target = bmy.class, method = "cfM(LdKW;Ldve;Lbig;LkbG;)V", at = At.ENTRY, id = "track-menu-args")
   public static void trackMenuArgs(@Arg(0) dKW menu, @Arg(1) dve owner, @Arg(2) big header) {
      ARGS.set(new Object[]{menu, owner, header});
   }

   @Hook(target = bmy.class, method = "cfM(LdKW;Ldve;Lbig;LkbG;)V", at = At.BEFORE_RETURN, id = "track-menu")
   public static void trackMenu() {
      Object[] a = ARGS.get();
      ARGS.remove();
      try {
         if (a != null) {
            NocTracks.menu((dKW) a[0], (dve) a[1], (big) a[2]);
         }
      } catch (Throwable t) {
         TrackPresets.log("track menu", t);
      }
   }

   /** baQ.beI(dMt, double, double, eqv): the arranger's background menu. */
   @Hook(target = aZy.class, method = "cfM(LdKW;DDLeoV;)V", at = At.ENTRY, id = "area-menu-args")
   public static void areaMenuArgs(@Arg(0) dKW menu) {
      NODE.set(menu);
   }

   @Hook(target = aZy.class, method = "cfM(LdKW;DDLeoV;)V", at = At.BEFORE_RETURN, id = "area-menu")
   public static void areaMenu(@This aZy area) {
      Object m = take();
      try {
         if (m instanceof dKW menu) {
            NocTracks.areaMenu(menu, area.BBT()); // vlg: its track view
         }
      } catch (Throwable t) {
         TrackPresets.log("area menu", t);
      }
   }

   /** baN.beI(dwF, dMt): the arranger's right-click menu (empty space and lanes). */
   @Hook(target = aZv.class, method = "cfM(Ldve;LdKW;)V", at = At.ENTRY, id = "arranger-menu-args")
   public static void arrangerMenuArgs(@Arg(1) dKW menu) {
      NODE.set(menu);
   }

   @Hook(target = aZv.class, method = "cfM(Ldve;LdKW;)V", at = At.BEFORE_RETURN, id = "arranger-menu")
   public static void arrangerMenu(@This aZv arranger) {
      Object m = take();
      try {
         if (m instanceof dKW menu) {
            NocTracks.arrangerMenu(menu, arranger.gfw()); // dNa: its project
         }
      } catch (Throwable t) {
         TrackPresets.log("arranger menu", t);
      }
   }

   /** aNi.beI(dwF, dMt): the arranger timeline's right-click menu. */
   @Hook(target = aMh.class, method = "cfM(Ldve;LdKW;)V", at = At.ENTRY, id = "lane-menu-args")
   public static void laneMenuArgs(@Arg(1) dKW menu) {
      NODE.set(menu);
   }

   @Hook(target = aMh.class, method = "cfM(Ldve;LdKW;)V", at = At.BEFORE_RETURN, id = "lane-menu")
   public static void laneMenu(@This aMh timeline) {
      Object m = take();
      try {
         if (m instanceof dKW menu) {
            NocTracks.laneMenu(menu, timeline);
         }
      } catch (Throwable t) {
         TrackPresets.log("lane menu", t);
      }
   }

   /** bac.beI(dwF, dMt): a panel's background menu; ours goes right after "Add Group Track" (alv.Gef). */
   @Hook(target = aYH.class, method = "cfM(Ldve;LdKW;)V", at = At.REPLACE_CALL, callOwner = akw.class, call = "MRY(LdKW;LaBW;Lakn;)V", id = "panel-menu")
   public static void panelMenu(akw items, dKW menu, aBW panel, akn where) {
      items.MRY(menu, panel, where); // Bitwig's own items
      try {
         NocTracks.panelMenu(menu, panel);
      } catch (Throwable t) {
         TrackPresets.log("panel menu", t);
      }
   }

   /** rmj.Gef(Object, Awj): a dropped browser item; a one-track preset adds that track, not a "Project" group. */
   @Hook(target = DPq.class, method = "MRY(Ljava/lang/Object;Lcom/bitwig/flt/document/core/master/IbI;)Lcom/bitwig/flt/document/core/master/zwV;",
         at = At.ENTRY, id = "drop-args")
   public static void dropArgs(@Arg(0) Object item, @Arg(1) IbI target) {
      DROP.set(new Object[]{item, target});
      try {
         TrackPresets.log("Track presets: drop reached (" + (item == null ? "null" : item.getClass().getName()) + ", "
            + (target == null ? "no file" : String.valueOf(target.cfM())) + ")", null);
      } catch (Throwable ignored) {
      }
   }

   private static final ThreadLocal<Object[]> DROP = new ThreadLocal<>();

   /**
    * The file's sub-item (Lpf.MgQ(): which track of the project, as an index; empty = the whole project as a
    * group). A one-track preset with no sub-item reads as "0", so Bitwig's own code adds just that track.
    * (WRAP_RETURN below only sees the method's last return, not the "whole project" one.)
    */
   @Hook(target = DPq.class, method = "MRY(Ljava/lang/Object;Lcom/bitwig/flt/document/core/master/IbI;)Lcom/bitwig/flt/document/core/master/zwV;",
         at = At.REPLACE_CALL, callOwner = z2y.class, call = "FzB()Ljava/lang/String;", id = "drop-track-index")
   public static String dropTrackIndex(z2y file) {
      String sub = file.FzB();
      try {
         Object[] a = DROP.get();
         if ((sub == null || sub.isEmpty()) && a != null && a[0] instanceof g2L doc) {
            String index = NocTracks.dropIndex(doc, file);
            if (index != null) {
               return index;
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: drop index", t);
      }
      return sub;
   }

   @Hook(target = DPq.class, method = "MRY(Ljava/lang/Object;Lcom/bitwig/flt/document/core/master/IbI;)Lcom/bitwig/flt/document/core/master/zwV;",
         at = At.WRAP_RETURN, id = "drop-track")
   public static Object dropTrack(@Return zwV result) {
      Object[] a = DROP.get();
      DROP.remove();
      if (a == null) {
         TrackPresets.log("Track presets: drop hook ran without its arguments", null);
      }
      try {
         if (a != null) {
            Object mine = NocTracks.dropped(result, a[0], a[1]);
            if (mine instanceof zwV s) {
               return s;
            }
         }
      } catch (Throwable t) {
         TrackPresets.log("drop", t);
      }
      return result;
   }

   // ------------------------------------------------------------------ a dropped preset's FX tracks

   /** DPq.cfM(IG1, oRV): a dropped project's tracks are about to go in. */
   @Hook(target = DPq.class, method = "cfM(Lcom/bitwig/flt/document/core/master/IG1;Lcom/bitwig/base/async/oRV;)V",
         at = At.ENTRY, id = "drop-insert-args")
   public static void dropInsertArgs(@Arg(0) IG1 tracks) {
      DROP_INSERT.set(tracks);
   }

   private static final ThreadLocal<IG1> DROP_INSERT = new ThreadLocal<>();

   /** Its first step asks the list they go into for its project: that list is where to look for them after. */
   @Hook(target = DPq.class, method = "cfM(Lcom/bitwig/flt/document/core/master/IG1;Lcom/bitwig/base/async/oRV;)V",
         at = At.REPLACE_CALL, callOwner = ruS.class, call = "cc_()Lcom/bitwig/flt/document/core/master/g2L;",
         id = "drop-insert-into")
   public static g2L dropInsertInto(ruS into) {
      g2L project = into.cc_();
      IG1 tracks = DROP_INSERT.get();
      DROP_INSERT.remove();
      try {
         if (tracks != null) {
            NocTracks.dropping(tracks.FzB(), into);
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: drop insert", t);
      }
      return project;
   }

   // ------------------------------------------------------------------ opening a track preset

   /**
    * Bitwig opening a project file (TL's open-document method, at the call that starts loading it): a double-
    * click in the browser, Enter, File > Open... A track preset is added at the end of the project the main
    * window shows instead, as Add Track Preset (at the End) does, rather than opened as a project (which
    * asked for a project folder and offered to move the file). Any other file opens as before.
    */
   @Hook(target = TL.class,
         method = "cfM(Ljava/lang/String;Lcom/bitwig/flt/document/core/master/MUF;ILjava/util/Set;Lcom/bitwig/base/async/oRV;)V",
         at = At.REPLACE_CALL, callOwner = Ac.class,
         call = "cfM(Ljava/io/File;ILcom/bitwig/flt/document/core/master/MUF;Ljava/util/Set;Lcom/bitwig/base/async/oRV;)V",
         id = "open-track-preset")
   public static void openTrackPreset(java.io.File file, int flags, MUF how, java.util.Set options, oRV done) {
      try {
         if (NocTracks.openAsPreset(file)) {
            return;
         }
      } catch (Throwable t) {
         TrackPresets.log("Track presets: opening " + file, t);
      }
      Ac.cfM(file, flags, how, options, done);
   }

   // ------------------------------------------------------------------ deleting a folder keeps its presets

   /**
    * Bitwig deleting files from the browser, after the user confirmed (cBP's delete task). A folder inside
    * Track Presets gives up its presets first: they move to the Track Presets folder, so deleting a folder only
    * removes the folder. Preset files themselves, when selected and deleted, are deleted as before.
    */
   @Hook(target = cBP.class, method = "cfM(Ljava/util/Set;)V", at = At.ENTRY, id = "delete-folder-keeps-presets")
   public static void beforeDelete(@Arg(0) java.util.Set files) {
      try {
         NocTracks.beforeDelete(files);
      } catch (Throwable t) {
         TrackPresets.log("Track presets: before deleting", t);
      }
   }
}
