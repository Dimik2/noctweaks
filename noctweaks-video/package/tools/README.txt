Tools for the NocTweaks Video mod.

The mod needs ffmpeg (https://ffmpeg.org) or mpv (https://mpv.io): either one decodes the pictures for the
Video panel and the clips' film strips, and makes the WAV of a video's sound.

The zip comes with ffmpeg 6.0, a static build (one file) for each system: ffmpeg-windows.gz,
ffmpeg-macos-arm.gz, ffmpeg-macos-intel.gz and ffmpeg-linux.gz. The mod unpacks the one for this computer to
ffmpeg/ the first time it needs it. Licence and build notes: ffmpeg-licence/. Source:
https://github.com/noctaur-dev/noctweaks/releases/tag/third-party-sources
(ffmpeg-6.0-source.tar.gz), and https://github.com/FFmpeg/FFmpeg/tree/n6.0.

The mod also uses an ffmpeg or mpv installed on the computer (on the PATH, Homebrew, /usr/bin), so you can
put another one here or install your own. ffmpeg comes first and mpv is the fallback: with both, ffmpeg
decodes the pictures and makes the WAVs, unless Settings > Locations > Video > Decode pictures with says mpv.
