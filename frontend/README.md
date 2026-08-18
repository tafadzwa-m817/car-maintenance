# Car Maintenance System — Frontend

React + TypeScript + Vite single-page app using Material UI, consuming the
Spring Boot JWT REST API.

## Prerequisites
- Node 18+ (tested on Node 24) and npm.
- The backend running on `http://localhost:10010` (see the project root README).

## Run (development)

```bash
cd frontend
npm install
npm run dev
```

Open http://localhost:5173. The Vite dev server **proxies** `/api` and `/ws`
to `http://localhost:10010`, so the browser uses one origin and no backend CORS
config is required.

Sign in with a demo account: `admin`, `manager`, `mechanic` or `customer`. There
is no built-in password — the backend prints a one-time one to its console on
first startup, and each account is then held on the profile screen until it
chooses its own. The sidebar shows only the modules your role can access.

## Build (production)

```bash
npm run build     # type-checks and bundles to dist/
npm run preview   # serve the built bundle locally
```

For production, either serve `dist/` behind the same origin as the API, or set
`VITE_API_BASE_URL` (e.g. `VITE_API_BASE_URL=https://api.example.com npm run build`)
so the axios client targets the backend directly (enable CORS on the backend in
that case).

## Structure
- `src/api/` — axios client (JWT interceptor, transparent refresh-token retry,
  protected-file download helper) and a generic REST `crud()` helper.
- `src/auth/` — `AuthContext` (login/logout, access + refresh token persistence,
  role checks, forced-password-change flag).
- `src/components/` — app shell (`Layout`), `ProtectedRoute` (also gates accounts
  that must set a password), generic `CrudPage`, `AttachmentsPanel`,
  `UserAdminTable`, `StatCard`, `StatusChip`, state views.
- `src/pages/` — one page per module (~30), grouped to match the sidebar.
- `src/nav.tsx` — the grouped sidebar definition with per-item role visibility.
- `src/types.ts` — TypeScript mirrors of the backend DTOs.

## Notes
- Team Chat updates live via 4-second polling of the REST history endpoint
  (the backend also broadcasts over STOMP at `/ws` if you later add a socket client).
- GPS positions link out to Google Maps; wire in a map library later if desired.
- Most simple CRUD screens are driven by the shared `CrudPage` component; richer
  screens (Work Orders, Quotations, Digital Twin, dashboards) are bespoke.
