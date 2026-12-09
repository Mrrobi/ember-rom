# Ember

A quiet Android phone. Ember is a minimal Android 16 ROM with its own look:
ink-dark screens, one accent colour, text instead of icons, and nothing on
screen you did not ask for. It is Wi-Fi only (no SIM, no mobile data), and
it still runs the apps people need, with fingerprint unlock and the cameras.

Underneath, Ember is [LineageOS](https://lineageos.org). The operating
system and its apps come from LineageOS and the Android Open Source
Project. Ember wraps a LineageOS GSI in its own launcher, theme and
defaults. One part is Ember's own work and does not come from LineageOS:
**fingerprint unlock on the G8X**. The LineageOS GSI cannot use the G8X
under-display sensor on its own; Ember's fingerprint HAL, device node
labels and SELinux rules make it work. See [Credits](#credits).

First device: LG G8X ThinQ (LM-G850UM, codename `mh2lm`, Snapdragon 855).

| Lock screen | Home | All apps | Quick settings | Settings |
| --- | --- | --- | --- | --- |
| ![Lock screen](screenshots/lock.png) | ![Home](screenshots/home.png) | ![All apps](screenshots/apps.png) | ![Quick settings](screenshots/quick-settings.png) | ![Settings](screenshots/settings.png) |

## Status

Ember 0.1 runs as the daily system on a G8X.

| | |
| --- | --- |
| Boot, SELinux enforcing | works |
| Wi-Fi, app downloads (F-Droid, Aurora Store) | works |
| Fingerprint unlock (under-display sensor) | works (Ember's own work, see below) |
| Cameras | work |
| Mobile network, calls, SMS | removed on purpose |

## What Ember changes

Ember is built on a Generic System Image (GSI). The image builder takes a
LineageOS 23 GSI and turns it into Ember:

- **Launcher.** A new home screen written in Kotlin and Jetpack Compose: a
  large clock, pinned apps as words, one search box for apps and the web,
  and an A to Z list of every app. It replaces the stock launcher as the
  default home.
- **Palette.** Android's wallpaper-based colours (Monet) are switched off.
  Every system colour, about 400 of them, is fixed to the Ember palette, so
  quick settings, Settings and apps that use system colours all match.
- **Type.** Inter becomes the system font. Space Grotesk is used for display
  sizes, headlines and the lock screen clock. The base image's own Google
  Sans families point at the same two fonts, because Android 16 SystemUI and
  Settings ask for them by name.
- **Settings.** One quiet tone for every homepage icon (an ink circle with
  an ember glyph) in place of the stock rainbow, and cards that sit on ink.
- **Lock screen.** Ember wallpaper, a Space Grotesk clock in Ember orange.
- **Boot animation.** The ember dot and wordmark, breathing on ink.
- **Fingerprint unlock on the G8X.** Original work, not from LineageOS.
  The stock GSI cannot reach the G8X's under-display sensor. Ember brings
  its own fingerprint HAL for the sensor (`device/mh2lm/fingerprint/`),
  put in place of the vendor's at boot by `system/ember-early.sh`, labels
  the sensor's device node and adds the SELinux rules the HAL needs
  (`device/mh2lm/fingerprint.cil`), so fingerprint unlock works with
  SELinux enforcing. All of it lives on the system image.
- **Wi-Fi only.** The system image marks every telephony feature as
  unavailable (`system/ember-wifi-only.xml`), so Android drops every SIM,
  mobile network and calling screen. The vendor partition is not touched.
- **No Google.** Ember is built from the vanilla LineageOS GSI: no Google
  apps or services. [F-Droid](https://f-droid.org) and
  [Aurora Store](https://auroraoss.com) come preinstalled for apps; both are
  pinned by version and checksum in `tools/apps.lock`.
- **Less.** Dialer, messaging, the Lineage extras, screensavers, Google
  feedback and wellbeing apps, and the stock setup wizard are removed.

## How it works

The G8X is a Treble device: LG's hardware code lives on the vendor
partition, separate from the system partition. A GSI runs on top of it.
That is how the cameras work: they go through LG's closed vendor code,
which Ember uses unchanged (the release carries a copy of the vendor
image so the phone can be set up in one go). The fingerprint sensor needed
more than that: Ember's own HAL and SELinux rules connect the GSI to the
sensor's vendor code.

Everything that makes Ember look like Ember is a runtime resource overlay,
an app, a font or a small boot script. No Android source build is needed,
so the whole ROM builds on an ordinary laptop in a few minutes.

## Repository layout

| Folder | What it holds |
| --- | --- |
| `design/` | `tokens.json`: colours, type, radii. The single source for the palette. |
| `launcher/` | The Ember launcher (Kotlin, Jetpack Compose). |
| `overlays/` | Static resource overlays for the framework, SystemUI and Settings. |
| `system/` | `ember.rc`, `ember-early.sh` (device parts before the HALs start), `ember-setup.sh` (one-time settings on first boot) and the Wi-Fi only feature list. |
| `device/mh2lm/` | G8X fingerprint HAL, its screen overlays, SELinux rules and file labels. |
| `tools/` | Asset drawing, overlay build, palette and font generation, and the image builder. |
| `third_party/` | Font licences. |

## Building

You need:

- the Android SDK (platform 36, build-tools 36) and JDK 21;
- Python 3 with Pillow;
- a Linux machine or WSL with root for the image step (it loop-mounts ext4
  images), with `e2fsprogs` and `attr` installed;
- the vanilla LineageOS 23.2 GSI by MisterZtr,
  `LineageOS-23.2-20260524-VANILLA-EXT4-GSI.7z` from
  [SourceForge](https://sourceforge.net/projects/misterztr-gsi/files/LineageOS/Android%2016/),
  unpacked to its raw ext4 `.img`.

```sh
# 1. Launcher
./gradlew :launcher:assembleDebug

# 2. Wallpaper, boot animation, then the overlays (palette is generated here)
python tools/make-assets.py
tools/build-overlays.sh

# 3. F-Droid and Aurora Store, checked against tools/apps.lock
tools/fetch-apps.sh

# 4. The ROM (as root)
sudo OUT=/path/on/linux/fs BASE_SYSTEM=/path/to/LineageOS-23.2-...-VANILLA-EXT4-GSI.img \
    RELEASE=1 tools/build-image.sh
```

The last step writes `ember-system.img` (sized for the G8X system partition;
set `SYSTEM_SIZE` for other phones) and `vbmeta-disabled.img`. With
`RELEASE=1` it also writes `release/`: the compressed system image,
`vbmeta-disabled.img` and `SHA256SUMS`, as published on the Releases page.

## Installing on the G8X

Everything needed is on the [Releases](https://github.com/Mrrobi/ember-rom/releases)
page: Ember's system image plus the base images it runs on (kernel, device
tree, DSP firmware and vendor), all taken from a G8X running Ember. Nothing
else to find or download.

| File | Goes to | What it is |
| --- | --- | --- |
| `ember-0.1-mh2lm-system.img.xz` | `system_a` | Ember |
| `ember-0.1-mh2lm-vendor.img.xz` | `vendor_a` | Android 11 vendor (LG hardware code) |
| `ember-0.1-mh2lm-boot.img.xz` | `boot_a` | Kernel and ramdisk, no root |
| `ember-0.1-mh2lm-dtbo.img.xz` | `dtbo_a` | Device tree overlays |
| `ember-0.1-mh2lm-dsp.img.xz` | `dsp_a` | DSP firmware (sensors, audio) |
| `vbmeta-disabled.img` | `vbmeta_a` | Turns verified boot off so the images load |
| `flash-all.sh`, `flash-all.bat` | | Flash all of the above |
| `SHA256SUMS` | | Checksums |

You need:

- an LG G8X ThinQ with an **unlocked bootloader** (see the G8X forums on
  XDA). Tested on the LM-G850UM;
- [platform-tools](https://developer.android.com/tools/releases/platform-tools)
  (`fastboot`) on your computer;
- a backup of anything you want to keep.

Your own bootloader and modem firmware stay as they are: Ember does not ship
or flash any firmware. Slot b is not touched, so whatever is on it stays
bootable.

1. Download every file and check them: `sha256sum -c SHA256SUMS`.
2. Unpack the `.xz` files: `xz -d *.xz`, or 7-Zip on Windows.
3. Put the phone in fastboot mode: power off, then hold Volume Down and
   plug in USB (or `adb reboot bootloader`).
4. Flash, from the folder with the files:

   ```sh
   ./flash-all.sh --wipe     # Windows: flash-all.bat --wipe
   fastboot reboot
   ```

   `--wipe` erases the data partition. It is needed when coming from
   another ROM. Updating Ember over Ember, leave it out to keep your data.

The script runs these, if you prefer to type them:

```sh
fastboot set_active a
fastboot flash boot_a   ember-0.1-mh2lm-boot.img
fastboot flash dtbo_a   ember-0.1-mh2lm-dtbo.img
fastboot flash dsp_a    ember-0.1-mh2lm-dsp.img
fastboot flash vendor_a ember-0.1-mh2lm-vendor.img
fastboot flash system_a ember-0.1-mh2lm-system.img
fastboot flash vbmeta_a vbmeta-disabled.img
fastboot -w               # only when coming from another ROM
fastboot reboot
```

The first boot takes a few minutes and runs `ember-setup.sh` once: dark
mode on, Ember as the home app, the lock clock set to Ember orange. Change
any of these afterwards and they stay changed. Get apps from F-Droid or
Aurora Store; there are no Google apps or services.

## Palette

| Name | Hex | Use |
| --- | --- | --- |
| Ink | `#0D0D0C` | Ground |
| Graphite | `#1A1A18` | Surfaces, cards |
| Raised | `#2E2E2A` | Icon circles, raised surfaces |
| Slate line | `#2A2A27` | Borders, dividers |
| Ash | `#8E8C84` | Quiet text |
| Bone | `#EDEBE3` | Text |
| Ember | `#FF6A3D` | The one accent |
| Paper | `#F2F0E9` | Light mode ground |
| Card | `#E2DFD5` | Light mode surfaces |
| Ember deep | `#C2410C` | Light mode accent |

Type: Space Grotesk for the clock, titles and labels; Inter for everything
else.

## What is not in this repository

- The base GSI and every built image. Built images, and the base images
  Ember runs on (vendor, kernel, device tree, DSP), are on the Releases
  page, not in git.
- Phone firmware (bootloader, modem). Ember never ships or flashes it.

## Credits

Ember's own work is the launcher, the theme (palette, type, overlays,
wallpaper, boot animation), the image builder and **fingerprint support on
the LG G8X** (the HAL, device node labels and SELinux rules), which
was developed for Ember and is not part of LineageOS.

Everything else is other people's work:

- **[LineageOS](https://lineageos.org)**: the operating system Ember is
  built from. Ember starts from a LineageOS 23 GSI: the system apps,
  Settings, SystemUI, updates to Android 16 and years of device work all
  come from the LineageOS developers. Please support them.
- **[Android Open Source Project](https://source.android.com)**: the base
  that LineageOS builds on.
- **[TrebleDroid](https://github.com/TrebleDroid) (phh-treble)**: the
  Generic System Image work that lets one system image boot on phones like
  the G8X, and the people who build and publish LineageOS GSIs on top of it.
- **[MisterZtr](https://github.com/MisterZtr/LineageOS_gsi)**: builds and
  publishes the LineageOS 23.2 GSI that Ember starts from.
- **[F-Droid](https://f-droid.org)** and
  **[Aurora Store](https://gitlab.com/AuroraOSS/AuroraStore)**: the two app
  stores Ember ships, unchanged, under the GPL 3.0 (source at those links).
- **[Magisk](https://github.com/topjohnwu/Magisk)**: used during
  development to try theme changes on the phone without reflashing.
- **[Inter](https://github.com/rsms/inter)** by Rasmus Andersson and
  **[Space Grotesk](https://github.com/floriankarsten/space-grotesk)** by
  Florian Karsten: the two typefaces, under the SIL Open Font License 1.1
  (licences in `third_party/fonts/`).

## License

Ember's own code (the launcher, overlays, scripts and tools in this
repository) is under the [Apache License 2.0](LICENSE). See [NOTICE](NOTICE).
LineageOS, AOSP and the fonts keep their own licences.
