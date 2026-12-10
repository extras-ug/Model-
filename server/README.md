# Elijah Creative & Architecture Server

This folder is completely independent of the Android Gradle build (`:app`).

- `studioFeatures.js` — Standalone module implementing `.pdf`, Photoshop (`ps`), `illustrator`, `premiere`, `audition`, and `architecture` CAD workflows with real binary `.pdf`, `.png`, `.svg`, `.wav`, and EDL outputs.
- `server.js` — Standalone zero-dependency Node.js server that imports `studioFeatures.js`, persists generated artifacts in `server/output/`, and exposes:
  - `GET /api/health`
  - `GET /api/studio/features`
  - `POST /api/studio/run`
  - `GET /api/studio/files/:filename`

## Start the Server

```bash
node server/server.js
```

By default, the Elijah Android app imports and runs the independent Kotlin studio modules (`com.example.studio.CreativeStudioCatalog` & `com.example.studio.StudioEngine`) directly from files with zero server required. When you start `server.js`, switch Studio Mode in the app to **Server** and point it to your server URL (e.g. `http://10.0.2.2:8787` on emulator or your LAN IP on a phone).
