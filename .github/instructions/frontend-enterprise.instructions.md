---
applyTo: "frontend/drivio-mobile/**"
---

# Drivio Frontend Engineering Rules

- Follow `.github/skills/frontend-enterprise-engineering/SKILL.md` for every React Native change.
- Routes in `src/app` contain orchestration only; components and logic live outside route files.
- Add tests before implementation or alongside a feature-focused TDD slice.
- Never render API URLs, issuer URLs, OAuth codes, tokens or stack traces in user-facing UI.
- Use a single source for app configuration and a separate adapter for backend HTTP calls.
- Keep components small and use typed props, stable dimensions and accessible controls.
- Store sensitive session data only in the approved secure session adapter.
- Run `npx tsc --noEmit`, `npm run lint`, `npx expo-doctor` and focused tests before commit.
