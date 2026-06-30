Playwright E2E tests for FokusFlow (simple smoke tests)

Prerequisites
- Node.js and npm installed
- Frontend dev server running: `npm start` (default serves at http://localhost:4200)

Install Playwright and run tests

1) From the frontend folder, install deps (only required once):

```bash
cd fokusflow-frontend-angular-figma
npm install
npx playwright install --with-deps
```

2) Start the dev server in another terminal:

```bash
npm start
```

3) Run the E2E tests:

```bash
npm run e2e
```

Notes
- The test `401-logout.spec.ts` intercepts the `/focus/api/v1/focus-blocks` request and returns a 401 to simulate an expired/invalid token.
- The test asserts that the frontend reacts by removing the token and navigating to `/login`.
