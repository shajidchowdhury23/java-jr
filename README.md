# Java Jr

A lightweight, browser-based Java playground and mini IDE.
Open the site, write Java, Run, Debug, Learn. No install, no login.

**Status:** Phase 1 complete (editor, local history, backend foundation).
Run / Stop / Debug / Beautify / Download are disabled until later phases.

## Quick start
Backend (folder `backend`):  `mvn spring-boot:run`
Frontend (folder `frontend`): `npm install` then `npm run dev`
Open http://localhost:5173

Requirements: JDK 21, Maven 3.9+, Node.js 20+.

## Documentation
- [Requirements](docs/00-requirements.md)
- [Architecture](docs/01-architecture.md)
- [Security model](docs/02-security-model.md)
- [API contract](docs/03-api-contract.md)
- [Roadmap](docs/04-roadmap.md)