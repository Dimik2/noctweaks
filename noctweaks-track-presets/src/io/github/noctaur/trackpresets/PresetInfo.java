package io.github.noctaur.trackpresets;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What a track preset holds, read from its .bwproject file for the preview: the track's name, its device
 * chain (plugins and Bitwig devices, in order; nested ones marked), its modulators, and how many clips and
 * notes it carries.
 *
 * A .bwproject is a plain Bitwig document ("BtWg" header, then objects of numbered classes with numbered
 * fields). Nothing here depends on Bitwig's classes: the file is read directly. Names: a device is an
 * object with a name (field 154) and a creator (field 155) in the track's chain; modulators are the same
 * under a "MODULATORS" container (field 697); class 191 is a clip, class 102 a note; class 4729 is the
 * track's own control device and is skipped. Encrypted documents (Bitwig's own content) are not read.
 */
final class PresetInfo {
   final String track;
   final List<String> devices;
   final List<String> modulators;
   final int clips;
   final int notes;
   final long size;
   final long modified;

   private PresetInfo(String track, List<String> devices, List<String> modulators, int clips, int notes, long size, long modified) {
      this.track = track;
      this.devices = devices;
      this.modulators = modulators;
      this.clips = clips;
      this.notes = notes;
      this.size = size;
      this.modified = modified;
   }

   private static final Map<String, PresetInfo> CACHE = Collections.synchronizedMap(new LinkedHashMap<>(16, 0.75f, true) {
      @Override
      protected boolean removeEldestEntry(Map.Entry<String, PresetInfo> eldest) {
         return size() > 24;
      }
   });

   /** The preset's summary, or null when the file can't be read (encrypted, truncated, not a project). */
   static PresetInfo read(File file) {
      if (file == null || !file.isFile()) {
         return null;
      }
      String key = file.getAbsolutePath() + "|" + file.length() + "|" + file.lastModified();
      PresetInfo cached = CACHE.get(key);
      if (cached != null) {
         return cached == NONE ? null : cached;
      }
      PresetInfo info = null;
      try {
         info = parse(document(file), file.length(), file.lastModified());
      } catch (Throwable t) {
         TrackPresets.log("Track presets: could not read " + file.getName() + " for the preview", t);
      }
      CACHE.put(key, info == null ? NONE : info);    // a file that can't be read is not read again
      return info;
   }

   private static final PresetInfo NONE = new PresetInfo("", List.of(), List.of(), 0, 0, 0, 0);

   /**
    * The document part of the file: everything before the plug-in states zip, whose start the header
    * keeps as 16 hex characters at 24 (0 when there is none), so a preset with large states is not read
    * whole on the UI thread.
    */
   private static byte[] document(File file) throws java.io.IOException {
      try (java.io.RandomAccessFile in = new java.io.RandomAccessFile(file, "r")) {
         long length = in.length();
         if (length < 42) {
            return new byte[0];
         }
         byte[] head = new byte[42];
         in.readFully(head);
         long end = length;
         try {
            long resources = Long.parseLong(new String(head, 24, 16, StandardCharsets.US_ASCII), 16);
            if (resources > 42 && resources < length) {
               end = resources;
            }
         } catch (NumberFormatException ignored) {
         }
         byte[] data = new byte[(int) Math.min(end, Integer.MAX_VALUE - 8)];
         System.arraycopy(head, 0, data, 0, 42);
         in.readFully(data, 42, data.length - 42);
         return data;
      }
   }

   // ------------------------------------------------------------------ the document

   /** One object of the document: its class and the few strings the preview needs. */
   private static final class Node {
      final int classId;
      String name, creator, presetId;
      final List<Node> children = new ArrayList<>(4);

      Node(int classId) {
         this.classId = classId;
      }
   }

   private static PresetInfo parse(byte[] data, long size, long modified) {
      if (data.length < 42 || data[0] != 'B' || data[1] != 't' || data[2] != 'W' || data[3] != 'g') {
         return null;
      }
      String header = new String(data, 0, 42, StandardCharsets.US_ASCII);
      int format = Integer.parseInt(header.substring(4, 8), 16);
      int serialization = Integer.parseInt(header.substring(8, 12), 16);
      int objectOffset = Integer.parseInt(header.substring(16, 24), 16);
      if (format != 3 || serialization != 2 || objectOffset <= 42 || objectOffset >= data.length) {
         return null;
      }
      Reader reader = new Reader(data, objectOffset);
      Node root = reader.object(reader.i32());

      String[] track = {""};
      List<String> devices = new ArrayList<>();
      List<String> modulators = new ArrayList<>();
      int[] counts = new int[2];
      walk(root, "", false, false, track, devices, modulators, counts);
      return new PresetInfo(track[0], devices, modulators, counts[0], counts[1], size, modified);
   }

   private static void walk(Node node, String container, boolean nested, boolean inModules, String[] track,
                            List<String> devices, List<String> modulators, int[] counts) {
      if (node.classId == 191) {
         counts[0]++;
      } else if (node.classId == 102) {
         counts[1]++;
      } else if (node.classId == 144 && track[0].isEmpty() && node.name != null) {
         track[0] = node.name;
      }
      if (!inModules && node.name != null && node.creator != null && node.classId != 4729 && node.classId != 42) {
         String label = node.name + (node.creator.isEmpty() || "Bitwig".equals(node.creator) ? "" : " (" + node.creator + ")");
         if ("MODULATORS".equals(container)) {
            modulators.add(label);
         } else {
            devices.add(nested ? "\u2022 " + label : label);
         }
      }
      String inner = node.presetId != null ? node.presetId : container;
      boolean innerModules = inModules || "MODULES".equals(inner);      // a Grid's modules are not devices
      boolean innerNested = nested || (!inner.isEmpty() && !"MODULATORS".equals(inner));
      for (Node child : node.children) {
         walk(child, inner, innerNested, innerModules, track, devices, modulators, counts);
      }
   }

   /** Reads the object graph, keeping only the few strings the preview uses. */
   private static final class Reader {
      private final byte[] d;
      private int p;

      Reader(byte[] data, int start) {
         d = data;
         p = start;
      }

      private void need(int n) {
         if (p + n > d.length) {
            throw new IllegalStateException("truncated document at " + p);
         }
      }

      int u8() {
         need(1);
         return d[p++] & 0xFF;
      }

      int i16() {
         need(2);
         int v = ((d[p] & 0xFF) << 8) | (d[p + 1] & 0xFF);
         p += 2;
         return (short) v;
      }

      int i32() {
         need(4);
         int v = ((d[p] & 0xFF) << 24) | ((d[p + 1] & 0xFF) << 16) | ((d[p + 2] & 0xFF) << 8) | (d[p + 3] & 0xFF);
         p += 4;
         return v;
      }

      void skip(long n) {
         if (n < 0 || p + n > d.length) {
            throw new IllegalStateException("truncated document at " + p);
         }
         p += (int) n;
      }

      String string() {
         int raw = i32();
         int n = raw & 0x7FFFFFFF;
         boolean wide = (raw & 0x80000000) != 0;
         if (n > 67108864) {
            throw new IllegalStateException("string too long at " + p);
         }
         if (wide) {
            need(2 * n);
            String s = new String(d, p, 2 * n, StandardCharsets.UTF_16BE);
            p += 2 * n;
            return s;
         }
         need(n);
         String s = new String(d, p, n, StandardCharsets.ISO_8859_1);
         p += n;
         return s;
      }

      Node object(int classId) {
         if (classId == 4) {
            string();                      // a class given by name
         }
         Node node = new Node(classId);
         int next = i32();
         while (next != 0) {
            int fieldId = next;
            if (next == 1) {
               string();                   // a field given by name
               fieldId = -1;
            }
            int tag = u8();
            value(tag, fieldId, node);
            next = i32();
         }
         return node;
      }

      private void relativeRef(Node parent) {
         int disc = i32();
         if (disc == 1) {
            i32();
         } else {
            parent.children.add(object(disc));
         }
         string();
      }

      private void value(int tag, int fieldId, Node node) {
         switch (tag) {
            case 1, 5 -> skip(1);
            case 2 -> skip(2);
            case 3, 6, 11, 12 -> skip(4);
            case 4, 7 -> skip(8);
            case 8 -> {
               String s = string();
               switch (fieldId) {
                  case 154 -> node.name = s;
                  case 155 -> node.creator = s;
                  case 697 -> node.presetId = s;
                  default -> { }
               }
               if (fieldId == 347) {
                  node.name = s;             // the track's own name field
                  if (node.classId == 144) {
                     node.creator = null;   // a track is not a device
                  }
               }
            }
            case 9 -> node.children.add(object(i32()));
            case 10 -> { }
            case 13, 17 -> skip(i32());
            case 14 -> skip(2L * i32());
            case 15, 23 -> skip(4L * i32());
            case 16, 24 -> skip(8L * i32());
            case 18 -> {
               int next = i32();
               while (next != 3) {
                  if (next == 1 || next == 2) {
                     i32();
                  } else if (next == 5) {
                     relativeRef(node);
                  } else if (next != 0) {
                     node.children.add(object(next));
                  }
                  next = i32();
               }
            }
            case 20 -> {
               if (u8() != 0) {
                  while (true) {
                     string();
                     node.children.add(object(i32()));
                     if (u8() == 0) {
                        break;
                     }
                  }
               }
            }
            case 21 -> skip(16);
            case 22 -> skip(16);
            case 25 -> {
               int n = i32();
               for (int i = 0; i < n; i++) {
                  string();
               }
            }
            case 26 -> relativeRef(node);
            default -> throw new IllegalStateException("unknown value tag " + tag + " at " + (p - 1));
         }
      }
   }
}
