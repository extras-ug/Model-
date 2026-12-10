# VibeReel Creative & Architecture Server

This folder is completely independent of the Android Gradle build (`:app`).

- `studioFeatures.js` — Standalone module implementing `.pdf`, Photoshop (`ps`), `illustrator`, `premiere`, `audition`, and `architecture` workflows.
- `server.js` — Standalone zero-dependency Node.js server that imports `studioFeatures.js` and exposes:
  - `GET /api/health`
  - `GET /api/studio/features`
  - `POST /api/studio/run`

## Start the Server

```bash
node server/server.js
```

By default, the Android app imports and executes the independent Kotlin studio module (`com.example.studio.CreativeStudioCatalog` & `com.example.studio.StudioEngine`) directly from files with zero server required. When you start `server.js`, you can point the Studio Engine mode inside the app to your server URL (e.g. `http://10.0.2.2:8787` on emulator or your LAN IP on a phone).
