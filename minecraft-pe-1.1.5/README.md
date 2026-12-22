# Minecraft PE 1.1.5 — Android 16 / ARM64 analysis

This folder is reserved for analysis of a user-provided Minecraft PE 1.1.5 build.

## What to upload

- APK or split APK files, if you have permission to share them.
- Prefer a private repository or a private GitHub Release for proprietary game binaries. Do not commit copyrighted APKs to this public repository.
- Optional: APK metadata, `arm64-v8a` / `armeabi-v7a` library listings, crash logs, and extracted manifest (remove personal data).

## Initial checks

1. APK package name, version and signing certificate.
2. Supported ABIs (`arm64-v8a`, `armeabi-v7a`).
3. Native `.so` libraries and their dependencies.
4. Android manifest / target SDK / storage and permission behavior.
5. Android 16 launch and runtime compatibility.

## Important

This is an analysis workspace, not a port. A 32-bit-only native game cannot be made 64-bit by changing the manifest or renaming libraries; porting requires compatible 64-bit native code or source code. No original game binaries are included in this commit.