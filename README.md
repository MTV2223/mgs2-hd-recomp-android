# MGS2 HD Recomp for Android

Metal Gear Solid 2 from the Xbox 360 HD Collection, recompiled to run natively on Android. Not an
emulator: the game's program is translated to ARM code ahead of time, with the
[ReXGlue](https://github.com/rexglue/rexglue-sdk) recompiler.

**The game is playable from start to finish.**

**[Download the app](https://github.com/MTV2223/mgs2-hd-recomp-android/releases)** ·
**[Report a bug](https://github.com/MTV2223/mgs2-hd-recomp-android/issues/new/choose)**

| Game | Status |
| --- | --- |
| Metal Gear Solid 2: Sons of Liberty | Playable from start to finish, here |
| [Metal Gear Solid 3: Snake Eater](https://github.com/MTV2223/mgs3-hd-recomp-android) | Playable from start to finish |
| [Metal Gear Solid: Peace Walker](https://github.com/MTV2223/mgspw-hd-recomp-android) | Playable from start to finish |
| [Metal Gear Solid V: Ground Zeroes](https://github.com/MTV2223/mgsgz-recomp-android) | Early test version |

**The app has no game files and no game code.** It reads your own disc and builds the game on your device,
once. It is a fan project, not made or supported by Konami. Please do not ask for or share disc images.

## What to expect

- **Playable from start to finish.**
- Tested on one device so far: Retroid Pocket 6 (Snapdragon 8 Gen 2), 60 FPS at 1080p in the first areas
  of the Plant chapter. The Tanker's rain and its heaviest cutscenes dip at 1080p, and the rain holds 60 at 900p.
  Something wrong in a
  later part? Please tell us.
- Needs Android 11 or newer, 64 bit. Android 11 and 12 are new and untested, so please tell us
  how it goes. Snapdragon with an Adreno 6xx or 7xx GPU is recommended, because the app includes the Turnip driver by Mr_Purple_666 for it. Other GPUs are untested.
- Best with a gamepad, built in or connected. Without one, touch controls show on the screen.

## What you need

- Your own dump of **MGS HD Collection disc 1** for Xbox 360, as an ISO. It must be the version with
  title 4B4E0840, media 34C740C3, version 0.0.0.4. The app checks this first.
- About 1.2 GB of free space on the device while the game is built, besides the ISO.

## Install and play

1. Download `MGS2-HD-Recomp-App-v0.26.apk` from the [releases](https://github.com/MTV2223/mgs2-hd-recomp-android/releases)
   and install it.
2. Copy your ISO to the device. Open the app and tap **Choose your disc**.
3. Tap **Build the game** and wait until it says **Play**. This happens once. It keeps all cores busy for some
   minutes, so the device gets warm.
4. In the game, **Back** opens the quick menu, with the settings below and Quit.

Keep the ISO on the device, the game reads its data from there.

**Free up space:** this row on the start screen trims your disc image. It makes a copy of about 3.7 GB that has only this
game, instead of 8.7 GB. It needs that much free space while it copies. When the copy is checked, the game uses it, and
you can delete the full image from the device. The game does not have to be built again. MGS3 is on the same disc: if you play both, make
a copy in each app before you delete the full image. On a PC,
`python tools/trim_disc.py mgs2 disc1.iso "MGS2 only.iso"` does the same.

**Touch controls:** an Xbox gamepad on the screen. It shows by itself when no gamepad is connected. Set it to **Always**
or **Off** on the start screen or in the quick menu. The left stick starts where your thumb lands on the left half, the
right stick on the right half. **MENU** opens the quick menu. Touch controls work together with gyro aiming.

**Graphics:** choose the resolution on the start screen, and 60 or 30 FPS there or in the quick menu.

| Setting | Good for |
| --- | --- |
| 1080p | Snapdragon 8 Gen 2 and faster |
| 900p | the same devices, for the heaviest scenes |
| 720p, or 720p sharpened to 1080p | most devices |
| 540p, sharpened to 720p | slower devices |

30 FPS is not slow motion: the game keeps its full speed and only every second picture is drawn. That is about half
the work for the graphics chip, so it helps slower devices and saves battery.

**Gyro aiming:** press **Back** in the game and turn on **Gyro aiming**. Move the device to aim in first person, also
together with the stick. **Gyro sensitivity** goes from 50% to 300%. It is off at first.

**D-pad stealth walk:** also in the quick menu, off at first. The D-pad then walks slowly and quietly, as in MGS3,
instead of running. It keeps its own functions in menus and the codec, with LT or RT held to choose items and weapons,
and with RB held to aim in first person.

**News:** the start screen shows messages for all apps of this collection, from
[this file](https://github.com/MTV2223/mgspw-hd-recomp-android/blob/main/live/messages.txt), and tells you when a new
version is out. For that, the app reads GitHub when you open it. It sends no data about you, but GitHub sees your internet
address, as with any page.

**Game art:** the picture on the start screen is on your own disc, in the digital manual. The app reads it when you choose
the disc. A trimmed disc image does not have it: choose your full disc image once, then you can go back to the trimmed one.

**Home screen icon** puts an icon with that picture on your home screen. The app itself has no pictures of the game. If you
do not want the first icon there any more, hold it and choose Remove. Do not choose Uninstall, which deletes the game.

**Skip intro logos:** on the start screen, off at first. The game goes straight to the opening movie. Start skips that too.

**Updating:** install the new version over the old one. Your saves stay. From v0.16 on, the app keeps the built game, and
most updates take only seconds. Coming from v0.14, it builds the game one more time.

## Report a bug

1. In the app, leave **Test log** on Basic and play until it happens.
2. Go back to the start screen and choose **Share logs**. The ZIP is also saved in Download. It has your
   device model, Android version, driver, the name of your disc file and performance numbers.
3. Open an issue here with the ZIP, where in the game it happened, and a picture or video if you can.

If the game looks wrong, also try with **Fast graphics** off and tell us whether that changes it.

## Known problems

- At 1080p, the Tanker's rain and some cutscenes run below 60 FPS on a Snapdragon 8 Gen 2. Try 900p there. The game slows down with the frame rate.

## More native ports

Looking for more games that run natively on Android handhelds? See [Recompa](https://recompa.app/), a free and
open source launcher and catalog of ports. This project is not in its catalog yet.

## Credits

[ReXGlue SDK](https://github.com/rexglue/rexglue-sdk) by Tom Clay, built on the work of the
[Xenia](https://xenia.jp) project. Turnip is part of [Mesa](https://mesa3d.org), built by Mr_Purple_666.
[libadrenotools](https://github.com/bylaws/libadrenotools) by Billy Laws. The MetalGearSolidHDiOS project
documented several of the game's problems. All licenses: `sdk/licenses` and `common/android/assets/licenses.txt`.

The compiler in the app is the Clang of [Zig](https://ziglang.org), unchanged.

## Build it yourself

You do not need this to play. `build.sh "/path/to/disc1.iso"` on Ubuntu 24.04, or your ISO dropped on
`Build on Windows.bat` with WSL (`wsl --install -d Ubuntu-24.04`), builds an APK with the game already in it. Keep
that APK to yourself, it contains the game's code. `tools/app/` has the scripts that pack the public app.

`sdk/` is ReXGlue 0.16.0 compiled for Android with the changes in `patches/`. To compile it yourself, apply
them to the v0.16.0 source, the sdl3 one in `thirdparty/sdl3`. The xma one is already in the large one.
