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
| Wi-Fi, app downloads (Play Store) | works |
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
  its own fingerprint HAL for the sensor, labels the sensor's device node
  and adds the SELinux rules the HAL needs (`device/mh2lm/fingerprint.cil`),
  so fingerprint unlock works with SELinux enforcing.
- **Wi-Fi only.** Telephony features are removed from both system and
  vendor, so Android drops every SIM, mobile network and calling screen.
- **Less.** Dialer, messaging, the Lineage extras, screensavers, Google
  feedback and wellbeing apps, and the stock setup wizard are removed.

## How it works

The G8X is a Treble device: LG's hardware code lives on the vendor
partition, separate from the system partition. A GSI runs on top of it.
That is how the cameras work: they go through LG's closed vendor code,
which Ember uses as it is and never ships. The fingerprint sensor needed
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
| `system/` | `ember.rc` and `ember-setup.sh`: one-time settings on first boot (dark mode, home app, lock clock colour). |
| `device/mh2lm/` | G8X SELinux rules for the fingerprint HAL. |
| `tools/` | Asset drawing, overlay build, palette and font generation, and the image builder. |
| `third_party/` | Font licences. |

## Building

You need:

- the Android SDK (platform 36, build-tools 36) and JDK 21;
- Python 3 with Pillow;
- a Linux machine or WSL with root for the image step (it loop-mounts ext4
  images), with `e2fsprogs` and `attr` installed;
- a LineageOS 23 GSI for arm64 as a raw ext4 `system.img` (convert a sparse
  image with `simg2img` first).

```sh
# 1. Launcher
./gradlew :launcher:assembleDebug

# 2. Wallpaper, boot animation, then the overlays (palette is generated here)
python tools/make-assets.py
tools/build-overlays.sh

# 3. The ROM (as root)
sudo OUT=/path/on/linux/fs BASE_SYSTEM=/path/to/lineage-gsi-system.img \
    tools/build-image.sh
```

The last step writes `ember-system.img` (sized for the G8X system partition;
set `SYSTEM_SIZE` for other phones) and `vbmeta-disabled.img`.

### Vendor patch (G8X)

Wi-Fi only also needs the vendor partition's telephony files removed, and
the G8X fingerprint sensor needs a HAL and SELinux rules that work with a
GSI. The builder can patch a copy of your own phone's vendor image:

```sh
sudo OUT=... BASE_SYSTEM=... \
    BASE_VENDOR=/path/to/your/vendor.img \
    FP_MODULE=/path/to/fingerprint-hal-module \
    tools/build-image.sh
```

`FP_MODULE` is a folder laid out like a Magisk module, holding Ember's G8X
fingerprint HAL and its device overlays (sensor position on screen). The
HAL module is Ember's own work, distributed separately from this
repository; the SELinux rules it needs are here in `device/mh2lm/`. The
vendor image is never part of this repository. The patched `vendor-device.img` contains LG's code: keep it on
your own machine and never share it.

## Installing on the G8X

You need an unlocked bootloader, and you should have a full backup.
Flashing the wrong partition can leave the phone unable to boot.

From fastboot, on the slot you want Ember on (slot `a` here):

```sh
fastboot flash vbmeta_a vbmeta-disabled.img
fastboot flash vendor_a vendor-device.img   # only if you built the vendor patch
fastboot flash system_a ember-system.img
fastboot reboot
```

Your data partition is kept. The first boot runs `ember-setup.sh` once:
dark mode on, Ember as the home app, the lock clock set to Ember orange.
Change any of these afterwards and they stay changed.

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

- LG's vendor code, firmware or any dump of the phone.
- The base GSI and every built image.
- The built fingerprint HAL module (Ember's own work, distributed
  separately; its SELinux rules are in `device/mh2lm/`).

## Credits

Ember's own work is the launcher, the theme (palette, type, overlays,
wallpaper, boot animation), the image builder and **fingerprint support on
the LG G8X** (the HAL module, device node labels and SELinux rules), which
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
