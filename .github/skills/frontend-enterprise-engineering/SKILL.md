# Frontend Enterprise Engineering

Use esta skill em todas as implementações React Native/Expo do Drivio.

## Architecture

- Use Expo Router; cada arquivo em `src/app` é uma rota ou layout.
- Mantenha components, hooks, services, stores e types fora das rotas.
- Separe presentation, state, adapter HTTP e navigation por arquivos únicos.
- Evite componentes maiores que aproximadamente 200 linhas.
- Use SOLID: interfaces pequenas, injeção de dependências para adapters e hooks sem efeitos colaterais ocultos.
- Preserve feature-first organization: `src/features/<feature>/{components,hooks,services,types}`.

## Quality and Testing

- TDD: escreva primeiro o teste focado da regra ou componente.
- Unit tests testam decisões puras, stores e hooks; não testam implementação visual por snapshot frágil.
- Integration tests testam navegação, callback OAuth e adapters HTTP com mocks.
- Use Jest/Vitest only after it is added by a verified Expo SDK-compatible package path.
- Acceptance criteria must include happy path, cancel/error, loading and offline states.
- Every security-sensitive change requires authorization and token lifecycle tests.

## Sonar Quality Gates

- Zero new critical/blocker findings.
- No `any` unless explicitly documented and unavoidable.
- No hard-coded API URLs or secrets in UI/components.
- No duplicated blocks across feature implementations.
- Cognitive complexity and component size must stay within Sonar defaults.
- No secrets, access tokens or authorization codes in logs or source.
- Use meaningful names, no commented-out code and no dead exports.

## Security

- Access tokens belong only in Expo SecureStore on native platforms.
- Public web state must not persist access tokens in `sessionStorage` or `localStorage`.
- PKCE is mandatory; clients never contain a secret.
- UI role checks are not authorization; backend rules remain authoritative.
- Location and background permissions require explicit purpose and user action.
- API URLs are environment configuration and must not be rendered as product UI.

## UX

- Use calm enterprise ride-app language in Portuguese (pt-BR).
- Use icon buttons with accessible labels.
- Keep stable dimensions for cards, icons, buttons and navigation items.
- Do not use oversized marketing hero sections inside operational screens.
- Never display internal endpoints, stack traces or status payloads to users.
- Show retry, loading, empty and error states for every async operation.

## Git and Delivery

- Create one dedicated feature branch per frontend phase.
- Commit with Conventional Commits.
- Run typecheck, lint, Expo Doctor and focused tests before commit.
- Do not merge or integrate before explicit approval.
- Update [docs/15-react-native-phases.md](../../../docs/15-react-native-phases.md) and the phase status.
