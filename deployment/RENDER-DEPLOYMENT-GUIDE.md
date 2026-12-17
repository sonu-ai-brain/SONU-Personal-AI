# SONU Render Deployment Guide

## Important current configuration
The existing Render web service was inspected and is currently configured with:
- Service ID: `srv-dcd9p3jncjis73a6anm0`
- Service URL: `https://sonu-personal-ai.onrender.com`
- Repository: `https://github.com/drajib91-del/SONU-Personal-AI`
- Root directory: `backend`
- Runtime: Node
- Build command: `npm install`
- Start command: `npm start`
- Configured branch: `feature/sonu-knowledge-study-assistant`
- Render workspace: `d.rajib91@gmail.com` / My Workspace

**Do not change the production service branch until the candidate is reviewed and the owner explicitly approves deployment.**

## Candidate source
The candidate package branch is `release/sonu-master-upgrade-render-20261217`, created from `feature/sonu-premium-personal-ai-20261216`.

The premium branch compares as 118 commits ahead of the currently deployed knowledge-study branch. This makes it a candidate for review, not proof that every feature has been device-tested or that it is safe to deploy immediately.

## Dashboard deployment
1. Open the existing service in Render Dashboard.
2. Confirm the service is the SONU production backend and inspect its current settings.
3. Review the candidate branch diff and all pending migrations first.
4. Confirm the Render service has the required environment variables (names below); do not paste secret values into GitHub, chat, or this repository.
5. Take/verify a Supabase backup before any database migration.
6. Only after explicit release approval, change the service branch to the approved release branch or merge the reviewed changes into the intended deployment branch.
7. Deploy and wait for Render to report the deploy as live.
8. Verify `GET /api/health`, then test authenticated chat, memory/task read, Knowledge Base inventory, named-file retrieval and web-search routing.
9. If any critical check fails, stop further rollout and use Render's rollback to the last known-good deploy.

## Required Render environment variable names
- `GEMINI_API_KEY` — secret, backend only.
- `SERPAPI_API_KEY` — optional/required according to configured search-provider path.
- `ACCESS_KEY` — shared secret used by the Android app; keep the existing value unless a coordinated client update is planned.
- `GEMINI_MODEL` — currently configured default is `gemini-3.5-flash-lite`.
- `SUPABASE_URL` — current project URL is recorded in Render Blueprint.
- `SUPABASE_SECRET_KEY` — secret; use backend-only secret key.
- `SONU_OWNER_ID` — must match the owner identifier used by existing SONU data.
- `TZ_NAME` — `Asia/Kolkata`.

Do not replace all environment variables with a partial list. Merge/add only after comparing existing settings. Never rotate `ACCESS_KEY` without updating the app configuration.

## Health and functional checks
- `GET /api/health` — service process and configuration status only.
- Authenticated `GET /api/memories` and `GET /api/tasks` — verify real database reads.
- Perform a controlled test write only with approval and clean up only that test record.
- Test Knowledge Base inventory and a named file query; confirm no unsolicited browser prompt.
- Test explicitly requested current web search and source URLs.
- Confirm Cloud/Local status remains truthful.

## Data protection
Render deploys code; it does not replace or migrate the user's Supabase records automatically. Keep Supabase database, Storage objects, owner IDs and secrets intact. Apply only reviewed additive migrations.
