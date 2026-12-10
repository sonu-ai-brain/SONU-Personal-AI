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

## স্থায়ী মেমোরি (Postgres)
`DATABASE_URL` সেট থাকলে মেমোরি ও টাস্ক Postgres-এ সংরক্ষিত হয় (রিস্টার্ট বা নতুন ডেপ্লয়েও মুছবে না)। সেট না থাকলে আগের মতো `data/db.json` ফাইল ব্যবহার হয়, যা Render Free-তে মুছে যেতে পারে।

1. Neon (neon.tech) বা Supabase-এ বিনামূল্যে একটি Postgres ডেটাবেস খুলুন।
2. Connection string কপি করুন (`postgres://...` দিয়ে শুরু)।
3. Render → সার্ভিস → Environment-এ `DATABASE_URL` নামে যোগ করুন এবং Save করুন।
4. `/api/health` খুলে `"storage":"postgres"` দেখলে চালু হয়েছে।

Connection string-এ পাসওয়ার্ড থাকে, তাই এটি GitHub বা চ্যাটে দেবেন না। টেবিল নিজে তৈরি হয়।
