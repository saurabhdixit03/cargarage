# CarGarage web app

The React + TypeScript front end of CarGarage. See the [main README](../README.md) for the whole project.

## Commands

| Command | What it does |
|---|---|
| `npm ci` | Installs the exact dependency versions from `package-lock.json` |
| `npm run dev` | Starts the development server at `http://localhost:5173`; `/api` requests go to the API on port 8080 |
| `npm run lint` | Checks the code with ESLint |
| `npm run build` | Type-checks with `tsc`, then builds the production files into `dist/` |

`npm run dev` needs the API running on port 8080 (see Getting started in the main README).

## Structure

| Folder | Contents |
|---|---|
| `src/api/` | `apiFetch` (adds the token and turns error responses into `ApiError`), the response types, and one TanStack Query hook per endpoint |
| `src/auth/` | The session (token, role, name and expiry) kept in `localStorage`, and the `RequireRole` route guard |
| `src/components/` | `layout/` (top bar, staff navigation), `ui/` (buttons, fields, cards, badges), `admin/` (staff forms) |
| `src/lib/` | Price and offer calculation in integer paise, and money and date formatting |
| `src/pages/` | One component per screen |
| `src/index.css` | The Tailwind CSS theme tokens: colours, fonts and corner radii |

## Conventions

- Every page handles its loading, empty, error and data states.
- Customer hooks use query keys under `['me', …]` and staff hooks under `['admin', …]`; every change refreshes the matching lists.
- Forms show the server's validation messages under the matching fields.
- Components use the theme's token classes (`bg-surface`, `text-muted`, `text-accent`, …) instead of fixed colours.