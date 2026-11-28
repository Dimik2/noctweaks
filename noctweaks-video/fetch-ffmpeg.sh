#!/bin/sh
# Puts ffmpeg (a static build: one file per system) in package/tools before a build. The builds are FFmpeg 6.0 as
# packaged by ffmpeg-static (github.com/eugeneware/ffmpeg-static): John Van Sickle's for Linux, gyan.dev's for
# Windows, and the macOS builds it lists.
#   sh fetch-ffmpeg.sh all          the universal zip: every system's ffmpeg (ffmpeg-<system>.gz); the mod
#                                   unpacks the one for the computer it's on
#   sh fetch-ffmpeg.sh windows | macos-arm | macos-intel | linux
#                                   one system's zip: just its ffmpeg (ffmpeg.gz)
#   sh fetch-ffmpeg.sh none         no ffmpeg
set -e
cd "$(dirname "$0")/package/tools"
rm -rf ffmpeg ffmpeg.gz ffmpeg-*.gz ffmpeg-licence
URL=https://github.com/eugeneware/ffmpeg-static/releases/download/b6.0

source_note() {
cat > ffmpeg-licence/SOURCE.txt <<TXT
This mod's zip includes ffmpeg 6.0, unchanged, as static builds from
$URL
(the ffmpeg-static project, github.com/eugeneware/ffmpeg-static): $1. FFmpeg is free software under the GNU GPL
(see LICENSE here, and README* for how each build was made). Its source code:
https://github.com/noctaur-dev/noctweaks/releases/tag/third-party-sources (ffmpeg-6.0-source.tar.gz),
and https://github.com/FFmpeg/FFmpeg/tree/n6.0.
TXT
}

platform() {
  case "$1" in
    windows) echo win32-x64 ;;
    macos-arm) echo darwin-arm64 ;;
    macos-intel) echo darwin-x64 ;;
    linux) echo linux-x64 ;;
    *) return 1 ;;
  esac
}

case "$1" in
  none) exit 0 ;;
  all)
    mkdir ffmpeg-licence
    for S in windows macos-arm macos-intel linux; do
      P=$(platform $S)
      curl -sSfL -o "ffmpeg-$S.gz" "$URL/ffmpeg-$P.gz"
      curl -sSfL -o "ffmpeg-licence/README-$S" "$URL/$P.README"
    done
    curl -sSfL -o ffmpeg-licence/LICENSE "$URL/win32-x64.LICENSE"
    source_note "ffmpeg-windows.gz (win32-x64), ffmpeg-macos-arm.gz (darwin-arm64), ffmpeg-macos-intel.gz (darwin-x64) and ffmpeg-linux.gz (linux-x64)"
    ;;
  *)
    P=$(platform "$1") || { echo "usage: fetch-ffmpeg.sh all|windows|macos-arm|macos-intel|linux|none"; exit 1; }
    curl -sSfL -o ffmpeg.gz "$URL/ffmpeg-$P.gz"
    mkdir ffmpeg-licence
    curl -sSfL -o ffmpeg-licence/LICENSE "$URL/$P.LICENSE"
    curl -sSfL -o ffmpeg-licence/README "$URL/$P.README"
    source_note "the $P build, ffmpeg-$P.gz"
    ;;
esac
