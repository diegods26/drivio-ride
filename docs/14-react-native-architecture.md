# React Native Frontend Architecture

## Platform

The Drivio mobile client uses Expo and React Native with TypeScript. Expo Router
provides file-based navigation and deep links. The first generated app is
`frontend/drivio-mobile`.

## Initial stack

- Expo SDK 58 / React Native 0.88.
- Expo Router for routes and native navigation.
- TanStack Query for REST server state and retries.
- Zustand for lightweight local UI/session state.
- Expo SecureStore for sensitive local values.
- Expo AuthSession and PKCE for browser-based OAuth2 authorization.
- Expo Location for foreground location permission and updates.
- React Native Safe Area Context and Screens for layout/navigation.

## Source layout

```text
src/
  app/            Expo Router layouts and screens
  config.ts       API, issuer and OAuth configuration
  providers/      application providers
  services/       backend adapters
  theme.ts        shared visual tokens
```

Route code stays in `src/app`; business adapters and providers remain outside
that directory.

## Backend contract

The app uses:

- `POST /api/v1/users` and `POST /api/v1/drivers` for registration;
- bearer JWTs for protected REST APIs;
- `/api/v1/rides` for passenger and driver ride workflows;
- `/ws/driver-location` with a bearer STOMP native header for driver location;
- `/api/v1/notifications` and `/api/v1/ratings` for engagement flows;
- `/actuator/health` for local readiness validation.

## OAuth boundary

The backend currently registers the public `drivio-web` client for redirect
`http://localhost:5173/auth/callback`. Mobile native and development builds need
explicit `drivio://` redirects registered on the authorization server before
OAuth login is enabled. The mobile app must use PKCE and must not embed a client
secret.

## Initial screen

The first screen validates backend connectivity, shows the configured API URL,
reports `UP`/`OFFLINE`, and exposes an explicit retry action. This screen is a
technical baseline, not a passenger or driver experience.

## Security boundaries

- access/refresh material belongs in SecureStore, not source or AsyncStorage;
- authorization headers are attached only to protected API calls;
- location permission is requested only after a clear user action;
- UI role checks do not replace backend authorization;
- environment variables must use `EXPO_PUBLIC_` values only for non-secret
  configuration.
