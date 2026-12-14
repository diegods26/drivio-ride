# React Native Delivery Phases

## Status

| Phase | Scope                                              | Status                                                      |
| ----- | -------------------------------------------------- | ----------------------------------------------------------- |
| 0     | Expo scaffold and backend connectivity             | Complete                                                    |
| 1     | Foundation, design system and passenger home shell | Complete; pending integration approval                      |
| 2     | Authentication, SecureStore and role routing       | In validation; OAuth PKCE redirects covered by backend test |
| 3     | Passenger registration and profile                 | Planned                                                     |
| 4     | Ride search, route selection and ride request      | Planned                                                     |
| 5     | Live ride, map, offers and WebSocket location      | Planned                                                     |
| 6     | Payment, ratings and notifications                 | Planned                                                     |
| 7     | Driver workflows and availability                  | Planned                                                     |
| 8     | Admin workflows and audit visibility               | Planned                                                     |
| 9     | Accessibility, offline states, E2E and release     | Planned                                                     |

## Phase 1: Foundation

### Goals

- Replace the technical welcome with a polished passenger home shell.
- Define responsive design tokens for spacing, typography, radius and colors.
- Build reusable button, icon, status and route card components.
- Establish feature folders and navigation placeholders without claiming API flows.
- Keep backend health visible as a development diagnostic, not as primary product UI.

### Acceptance criteria

- Home works on phone widths and desktop web without overlap.
- Primary ride action is accessible and visually dominant.
- Backend status does not obscure the main workflow.
- Reusable components use typed props and stable dimensions.
- TypeScript, ESLint, Expo Doctor and web bundling remain green.

### Gitflow

- Implementation branch: `feature/frontend-phase-1-foundation`
- Conventional commit after validation.
- Merge only after explicit approval.

## Phase 2: Authentication and Session

### Goals

- Complete Authorization Code with PKCE for web and native redirect URIs.
- Store access/expiry state in Expo SecureStore on native platforms.
- Prevent protected account screens from rendering without an active session.
- Display a retryable OAuth callback state for cancellation or exchange failure.
- Keep role routing disabled until the server exposes an explicit role claim or `/me` contract.

### Acceptance criteria

- Web redirect `http://localhost:8081/auth/callback` is registered.
- Native redirect `drivio://auth/callback` is registered.
- PKCE authorization and code exchange have backend tests.
- Access tokens are not stored in source, AsyncStorage or web session storage.
- PKCE verifier is temporary and removed after callback.
- Login and callback screens work in Expo web without layout overflow.
- Account logout invalidates local session state.

### Remaining gap

The backend does not yet expose role claims or a dedicated `/me` endpoint. Phase 2
must therefore verify session state, not infer passenger/driver/admin privileges.
Role routing moves to the phase that adds or consumes the explicit identity contract.

### Gitflow

- Implementation branch: `feature/frontend-phase-2-auth-session`
- Conventional commit after validation.
- Merge only after explicit approval.

## Visual identity

The mobile UI follows the Obsidian Blue direction:

- `#090D16` for the primary application background.
- `#121A29` for elevated surfaces and map panels.
- `#263449` for borders, muted surfaces and secondary controls.
- `#3B82F6` for primary actions, active navigation and route markers.
- `#F8FAFC` for primary text.
- `#94A3B8` for secondary text and disabled metadata.
- `#F87171` for destructive actions and offline/critical states.

Visual colors are centralized in `src/theme.ts`. Components and screens must
consume theme tokens instead of introducing one-off hex values. The palette is
shared across mobile and web, with platform-specific layout but no divergent
brand identity.

## Quality gates

- TypeScript strict mode has no errors.
- ESLint has no errors or warnings in changed files.
- Expo Doctor reports no dependency mismatch.
- Web bundle renders without console or layout errors.
- Native modules remain SDK-compatible.
- Tokens and secrets follow the backend contract and are never committed.

## Security gates

- Access tokens are stored only in Expo SecureStore.
- No client secret is present in application configuration.
- API URLs are environment-configurable and public values only.
- Role-sensitive UI routes remain secondary to backend authorization.
- Location permission is requested explicitly after a user action.
