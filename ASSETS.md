# Character and bundled dependencies — Zero 0.5

The character is a rigged 3D anime woman, rendered locally using Three.js and three-vrm. It has blinking, gaze, full-body procedural motion, sitting and leg swinging, gestures, and audio-amplitude-driven mouth shapes. This is approximate speech animation, not phoneme-accurate lip synchronization. The v0.1 moving image is no longer used.

## Avatar

`app/src/main/assets/avatar/companion.vrm` is the unchanged VRM1_Constraint_Twist_Sample, © 2022 pixiv Inc. It is a licensed sample, not exclusive commissioned Zero artwork.

Source: https://github.com/pixiv/three-vrm/tree/dev/packages/three-vrm/examples/models
License: VRM Public License 1.0 — https://vrm.dev/en/licenses/1.0/

The embedded permissions allow use by everyone, corporate commercial use, redistribution, and modification/redistribution. The embedded restrictions still apply, including the restriction on antisocial or hateful use. Preserve the embedded license metadata. See `licenses/AVATAR-METADATA.json` and `licenses/AVATAR.md`. The metadata thumbnail is embedded unchanged.

## Software

- Three.js 0.180.0, © Three.js authors — MIT.
- three-vrm 3.5.5 and its @pixiv packages, © pixiv Inc. — MIT.
- esbuild 0.25.12 (build tool), © Evan Wallace — MIT.
- OkHttp 4.12.0 and Okio JVM 3.6.0, © Square, Inc. — Apache License 2.0.
- Kotlin stdlib/JDK7/JDK8 1.9.10, © JetBrains s.r.o. and contributors — Apache License 2.0.
- JetBrains annotations 13.0, © JetBrains s.r.o. — Apache License 2.0.
- OkHttp's public suffix dataset carries its own bundled notice, reproduced in `licenses/OKHTTP-PUBLICSUFFIX-NOTICE.txt`.

License texts and notices are in `licenses/` and packaged in APK assets. Web dependency versions are locked in `web/package-lock.json`; Android dependency versions are in `app/libs/` filenames. No cloud API key or private signing key is included.
