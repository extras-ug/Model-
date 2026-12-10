# Elijah Creative, AI & Chemistry Server

This folder is completely independent of the Android Gradle build (`:app`).

- `studioFeatures.js` — Standalone module implementing `.pdf`, Photoshop (`ps`), `illustrator`, `premiere`, `audition`, and `architecture` CAD workflows with real binary `.pdf`, `.png`, `.svg`, `.wav`, and EDL outputs.
- `elijahScienceAiLogic.js` — Separate standalone logic module for AI, Science, and Chemistry Molecule Editing (periodic elements table, preset molecular structures, molecular formula/molar mass/DBE/TPSA & valence validator, V2000 `.MOL` generator, and AI chemistry/science assistant).
- `server.js` — Standalone zero-dependency Node.js server importing `studioFeatures.js` and `elijahScienceAiLogic.js`, exposing:
  - `GET /api/health`
  - `GET /api/studio/features`
  - `POST /api/studio/run`
  - `GET /api/studio/files/:filename`
  - `GET /api/elijah/science/presets`
  - `POST /api/elijah/science/analyze`
  - `POST /api/elijah/science/ai`
  - `POST /api/elijah/science/export-mol`

## Start the Server

```bash
node server/server.js
```

In the Elijah Android app, the **Elijah** taskbar screen contains **pure UI** and talks to `server/elijahScienceAiLogic.js` via `/api/elijah/science/*` when `server/server.js` is running (with an independent client logic module used automatically when offline).
