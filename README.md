# SONU Personal AI

SONU একটি Android-first বাংলা Personal AI Assistant। Android অ্যাপ, Node.js backend, Cloud AI, Termux Local AI, persistent memory এবং task/reminder workflow—সব মিলিয়ে এটি তৈরি হচ্ছে।

## বর্তমান আর্কিটেকচার

- **Android app:** Java-based Android application; বাংলা text chat, speech input, text-to-speech, conversation history, backend settings এবং Android actions।
- **Backend:** Node.js 20+ এবং Express; Gemini API, server-side tools, web research, memory ও task endpoints।
- **Cloud AI:** Google Gemini। Backend-এ `GEMINI_API_KEY` অথবা `GOOGLE_API_KEY` ব্যবহার হয়।
- **Database:** Supabase REST API; `sonu_memories` এবং `sonu_tasks` টেবিল ব্যবহার হয়।
- **Local AI:** Android ফোনের Termux-এ llama.cpp server চালিয়ে OpenAI-compatible local endpoint ব্যবহার করা যায়।
- **Authentication:** Android app থেকে backend-এ `x-access-key` header পাঠাতে হয়।

## Backend deploy (Render)

Repository-টি Render-এ Blueprint হিসেবে সংযুক্ত করলে `render.yaml` অনুযায়ী backend service তৈরি হবে।

Render Environment-এ অন্তত এগুলো কনফিগার করুন:

| Variable | ব্যবহার |
|---|---|
| `GEMINI_API_KEY` | Google AI Studio থেকে নেওয়া Gemini API key |
| `ACCESS_KEY` | Android app ও backend-এর মধ্যে shared secret |
| `SUPABASE_URL` | Supabase project URL |
| `SUPABASE_SECRET_KEY` | Backend-only Supabase secret key |
| `SONU_OWNER_ID` | SONU data-এর owner identifier |
| `GEMINI_MODEL` | ব্যবহারযোগ্য Gemini model ID |
| `TZ_NAME` | সময় অঞ্চল; India-র জন্য `Asia/Kolkata` |

কোনো API key, database secret বা access key GitHub, APK, screenshot বা chat-এ প্রকাশ করবেন না। এগুলো শুধু Render-এর Environment-এ রাখুন। `ACCESS_KEY` অবশ্যই শক্তিশালী ও ব্যক্তিগত রাখুন।

### Database

Supabase-এ backend-এর জন্য `sonu_memories` এবং `sonu_tasks` টেবিল থাকতে হবে। Backend এগুলোতে owner ID দিয়ে data filter করে। শুধু health endpoint-এ `databaseConfigured: true` দেখা মানে database query সফল হয়েছে—এমন নয়; বাস্তব memory/task read-write test-ও করতে হবে।

### Health check

- Public health: `GET /api/health`
- Android app-এর access key যাচাই: একই endpoint-এ `x-access-key` header পাঠান।
- Health response-এ `apiKeyConfigured` ও `databaseConfigured` configuration presence বোঝায়; provider/database-এর পূর্ণ কার্যকারিতা প্রমাণ করে না।

## Local AI (Termux)

Termux-এ Qwen GGUF model দিয়ে llama.cpp server চালানোর উদাহরণ:

```bash
llama-server -m ~/personal_ai/models/Qwen3-1.7B-Q4_K_M.gguf -c 2048 -t 3 --parallel 1 --reasoning-format none --reasoning off --host 127.0.0.1 --port 8080
```

এরপর Android app-এর backend settings-এ Local endpoint কনফিগার করুন। Local model-এর গতি ও উত্তরের মান ফোনের RAM, CPU এবং model quantization-এর ওপর নির্ভর করবে।

## Android APK build

GitHub Actions → **Build SONU APK** workflow চালান। সফল build হলে `SONU-debug-APK` artifact ZIP ডাউনলোড করে extract করে `app-debug.apk` ইনস্টল করুন।

বর্তমান debug build-এ `applicationIdSuffix '.youtube_test'` আছে; তাই এটি মূল installed SONU app-এর পাশাপাশি আলাদা package হিসেবে ইনস্টল হওয়ার জন্য কনফিগার করা। Release/distribution build আলাদা signing ও validation চায়।

## নিরাপত্তা ও স্থায়িত্ব

- Gemini API key কেবল backend environment-এ থাকবে।
- Supabase secret key Android app-এ রাখা যাবে না।
- Backend-এর protected API-তে `ACCESS_KEY` প্রয়োজন।
- Supabase connectivity, memory/task persistence এবং backup আলাদাভাবে পরীক্ষা করতে হবে।
- Android notification permission, battery restrictions এবং device reboot-এর পর reminder পুনরায় schedule হওয়া বাস্তব ফোনে যাচাই করতে হবে।
- কোনো paid hosting বা API usage চালু করার আগে খরচ ও অনুমতি যাচাই করতে হবে.

## Development principles

1. বিদ্যমান YouTube OAuth, Facebook integration, Supabase data এবং installed APK অক্ষত রাখা।
2. পরিবর্তনের আগে সংশ্লিষ্ট source ও current branch যাচাই করা।
3. প্রতিটি পরিবর্তনের পরে automated build এবং প্রাসঙ্গিক tests চালানো।
4. health response-কে end-to-end test-এর বিকল্প মনে না করা।
5. সফলতা কেবল বাস্তব test result দিয়ে নিশ্চিত করা।
