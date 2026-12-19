# Excluded binaries

This private repo contains Zero's code and docs. Binary files are kept in Aditya's local backup (not in Git) and must be restored to these paths before building.

| Path in repo tree | Size (bytes) | SHA-256 |
|---|---:|---|
| `app/libs/annotations-13.0.jar` | 17536 | `ace2a10dc8e2d5fd34925ecac03e4988b2c0f851650c94b8cef49ba1bd111478` |
| `app/libs/kotlin-stdlib-1.9.10.jar` | 1708006 | `55e989c512b80907799f854309f3bc7782c5b3d13932442d0379d5c472711504` |
| `app/libs/kotlin-stdlib-jdk7-1.9.10.jar` | 959 | `ac6361bf9ad1ed382c2103d9712c47cdec166232b4903ed596e8876b0681c9b7` |
| `app/libs/kotlin-stdlib-jdk8-1.9.10.jar` | 965 | `a4c74d94d64ce1abe53760fe0389dd941f6fc558d0dab35e47c085a11ec80f28` |
| `app/libs/okhttp-4.12.0.jar` | 789531 | `b1050081b14bb7a3a7e55a4d3ef01b5dcfabc453b4573a4fc019767191d5f4e0` |
| `app/libs/okio-jvm-3.6.0.jar` | 359580 | `67543f0736fc422ae927ed0e504b98bc5e269fda0d3500579337cb713da28412` |
| `app/src/main/assets/avatar/companion.vrm` | 10776032 | `12c2b97e95e700783a6a550dc0eee2d7880aeedccef9ae67bc4c5a2f0f2631a2` |

## How to restore

1. Copy each file from the local backup (`~/workspace/zero-recovered/zero-android/` on the build machine, or the original source zip) to the path above.
2. Verify SHA-256 matches the table.
3. Build as described in README.md. Signing keystores are never committed; use your own keystore for test builds (side-by-side `dev.zero.companion.test` if the original key is unavailable).
