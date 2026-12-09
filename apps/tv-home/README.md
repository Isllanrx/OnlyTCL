# tv-home (Custom Minimalist Launcher for TCL TV)

Lightweight Android TV launcher authored by Isllan Toso, using `tv_detox` as an initial architectural inspiration, redesigned for high performance on TCL hardware.

---

## Features

* Cold startup time < 150 ms.
* Zero advertisements, telemetry, or background services.
* Direct remote D-Pad navigation on a clean application grid.
* RAM footprint about 29 MB PSS with a still background and 66 MB with a live wallpaper (the media framework's native libraries), measured on the TV, compared to 250 MB on the stock Google TV LauncherX.
* Live wallpapers: ten slowed-down nature loops (HEVC 1080p30, motion-interpolated, seamless crossfade loop) played by the Realtek hardware decoder on the dedicated video plane. The player runs on its own thread and hands the decoder back as soon as another app opens, so switching apps stays as fast as with a still photo (176–191 ms measured, against 451–475 ms with the player on the UI thread).
* News row under *Inputs and games*: today's headlines from Agência Brasil, BBC News Brasil and Tecnoblog, with each story's picture and the source's logo. Feeds are streamed and stop after three usable stories, pictures are cached on disk at card size (RGB_565), refresh runs every 30 minutes only while the home screen is visible, and each source falls back to its last headlines. Terms in `assets/news-block.txt` hide matching headlines.
* Console tiles light up while the console is on. HDMI hot-plug stays high with an Xbox in standby and CEC is off on this TV, so power is read from the Xbox LAN discovery reply plus a port that only opens when it is awake, every 15 s while the home screen is visible.

The launcher code is under 700 KB. The live-wallpaper videos (about 59 MB, uncompressed inside the APK so they play straight from it) are not in the repository; their sources and the encoding recipe are in `docs/photo-credits.md`, and a build without them falls back to the Everest photo.

Binary releases are hosted at:
https://github.com/Isllanrx/OnlyTCL/releases/tag/v1.0.0
