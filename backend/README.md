# SONU AI Brain Backend

This service connects the native Android app to Claude. The Anthropic API key stays on the server.

## Render deployment
The repository Render Blueprint uses the backend folder as rootDir. Add these Render environment variables:
- ANTHROPIC_API_KEY: your Anthropic API key (never put it in Android or GitHub)
- ACCESS_KEY: a long random secret used by the Android app
- CLAUDE_MODEL: claude-sonnet-5-5
- TZ_NAME: Asia/Kolkata

After deploy, open /api/health on your HTTPS service. Expected: ok=true, auth=true, apiKeyConfigured=true. In SONU Android Settings enter the HTTPS service URL and ACCESS_KEY.

## API
GET /api/health
POST /api/chat (authenticated SSE stream)
GET /api/memories; DELETE /api/memories/:id
GET /api/tasks; POST /api/tasks/:id/toggle; DELETE /api/tasks/:id

## Persistence warning
This JSON file store is only a starter. Render's ephemeral filesystem can lose memories and tasks after restart or redeploy. Connect managed PostgreSQL/Supabase before relying on permanent memory. Do not enable paid services without approval.

## SONU web app (PWA)
`backend/public/` is served at `/` by the same Render service: chat (streaming), hands-free voice (Android Chrome),
memory/tasks, Knowledge Base upload and ask. Open the Render URL once, enter ACCESS_KEY, then Chrome menu → "Add to Home screen".
All `/api/*` routes still require the access key; the key is kept only in that browser.
