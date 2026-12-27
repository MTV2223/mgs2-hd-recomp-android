# MGS2 HD Recomp for Android

Metal Gear Solid 2 from the Xbox 360 HD Collection, recompiled to run natively on Android. Not an
emulator: the game's program is translated to ARM code ahead of time, with the
[ReXGlue](https://github.com/rexglue/rexglue-sdk) recompiler. **Early test version.**

**[Download the builder](https://github.com/MTV2223/mgs2-hd-recomp-android/releases)** ·
**[Report a bug](https://github.com/MTV2223/mgs2-hd-recomp-android/issues/new/choose)**

| Game | Status |
| --- | --- |
| Metal Gear Solid 2: Sons of Liberty | Early test version, here |
| Metal Gear Solid 3: Snake Eater | Coming soon |
| Metal Gear Solid: Peace Walker | Coming soon |

This download has **no game files and no game code**. You build the app on your PC from your own disc.
It is a fan project, not made or supported by Konami. Please do not ask for or share disc images or
finished APKs.

## What to expect

- Tested on one device so far: Retroid Pocket 6 (Snapdragon 8 Gen 2), 60 FPS at 720p in most of the
  Tanker chapter's first areas, with short dips in the busiest scenes. The rest of the game is not
  tested yet. That is where you come in.
- Needs Android 13 or newer, 64 bit. Snapdragon with an Adreno 6xx or 7xx GPU is recommended, because
  the app includes the Turnip driver by Mr_Purple_666 for it. Other GPUs are untested.
- Needs a gamepad, built in or connected.

## What you need

- Your own dump of **MGS HD Collection disc 1** for Xbox 360, as an ISO. It must be the version with
  title 4B4E0840, media 34C740C3, version 0.0.0.4. The builder checks this first.
- A PC with Windows 10 or 11, or Ubuntu 24.04. 8 GB of memory and 8 GB of free space.

## Build it

**Windows**

1. Open PowerShell and run `wsl --install -d Ubuntu-24.04`. Restart if it asks, open Ubuntu 24.04 once
   from the Start menu and choose a user name and password.
2. Unzip this download to a normal folder.
3. Drag your disc 1 ISO onto `Build on Windows.bat`.

**Ubuntu 24.04**

    bash build.sh "/path/to/disc1.iso"

The first time it asks for your Linux password to install tools, and to accept Google's license for the
Android build tools. Then it takes from 10 minutes to an hour. The APK appears in this folder.

## Play

1. Copy the APK and your ISO to the device. Keep both to yourself. Install the APK.
2. Open the app, choose **Game disc** and pick the ISO. Press **Play**.
3. **Back** opens the pause menu, with Quit.

To save space, `python tools/trim_disc.py mgs2 disc1.iso "MGS2 only.iso"` makes a copy of about 3.7 GB
that has only MGS2. The original is not changed. Keep it.

**Updating:** build the new version on the same PC and install it over the old one. That keeps your saves.

## Report a bug

1. In the app, leave **Test log** on Basic and play until it happens.
2. Go back to the start screen and choose **Share logs**. The ZIP is also saved in Download. It has your
   device model, Android version, driver, the name of your disc file and performance numbers.
3. Open an issue here with the ZIP, where in the game it happened, and a picture or video if you can.

If the game looks wrong, also try with **Fast graphics** off and tell us whether that changes it.

## Known problems

- Short dips below 60 FPS in the busiest scenes. The game slows down with the frame rate.
- 720p only for now.

## Coming soon

**Metal Gear Solid 3: Snake Eater** is next. It shares its graphics code with MGS2, so every bug you
report here helps it too. **Peace Walker** from disc 2 follows. There are no dates yet.

## More native ports

Looking for more games that run natively on Android handhelds? See [Recompa](https://recompa.app/), a free and
open source launcher and catalog of ports. This project is not in its catalog yet.

## Credits

[ReXGlue SDK](https://github.com/rexglue/rexglue-sdk) by Tom Clay, built on the work of the
[Xenia](https://xenia.jp) project. Turnip is part of [Mesa](https://mesa3d.org), built by Mr_Purple_666.
[libadrenotools](https://github.com/bylaws/libadrenotools) by Billy Laws. The MetalGearSolidHDiOS project
documented several of the game's problems. All licenses: `sdk/licenses` and `mgs2/android/assets/licenses.txt`.

`sdk/` is ReXGlue 0.16.0 compiled for Android with the changes in `patches/`. To compile it yourself, apply
them to the v0.16.0 source, the sdl3 one in `thirdparty/sdl3`.
