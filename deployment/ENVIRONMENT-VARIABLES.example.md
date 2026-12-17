# SONU Environment Variable Checklist

Names and descriptions only. Never commit actual secret values.

| Variable | Purpose | Notes |
|---|---|---|
| GEMINI_API_KEY | Gemini Cloud AI | Secret; backend only |
| SERPAPI_API_KEY | Search provider | Required only for configured provider path |
| ACCESS_KEY | Android-to-backend authentication | Preserve current value unless coordinated app update |
| GEMINI_MODEL | Cloud model identifier | Existing default gemini-3.5-flash-lite; verify availability |
| SUPABASE_URL | Supabase REST base URL | Existing SONU project |
| SUPABASE_SECRET_KEY | Backend database access | Secret; never embed in Android APK |
| SONU_OWNER_ID | Filters existing memory/task rows | Preserve current owner identifier |
| TZ_NAME | Date/time zone | Asia/Kolkata |

## Safe example (placeholders only)
```dotenv
GEMINI_API_KEY=<set-in-Render-only>
SERPAPI_API_KEY=<set-if-required>
ACCESS_KEY=<preserve-existing-value>
SUPABASE_URL=<existing-Supabase-project-URL>
SUPABASE_SECRET_KEY=<set-in-Render-only>
SONU_OWNER_ID=<existing-owner-id>
GEMINI_MODEL=gemini-3.5-flash-lite
TZ_NAME=Asia/Kolkata
```

- Never send actual values in chat.
- Never commit a real .env file.
- Do not use Replace All with an incomplete variable list.
- Masked values cannot be recovered from Render display; test configuration without exposing them.
