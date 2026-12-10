# SONU Personal AI

সোনু একটি Android-first বাংলা Personal AI Assistant। Android অ্যাপটি Cloud AI-কে আগে চেষ্টা করে; Cloud না চললে Termux-এ চলা Local Qwen/llama.cpp সার্ভারে ফিরে যায়।

## Android অ্যাপের বর্তমান সুবিধা
- বাংলা টেক্সট চ্যাট
- Android Speech Recognition দিয়ে বাংলা ভয়েস ইনপুট
- Android Text-to-Speech দিয়ে উত্তর শোনানো
- কথোপকথনের স্থানীয় ইতিহাস
- Cloud Backend URL ও Access Key সেটিংস
- Cloud ব্যর্থ হলে Local AI fallback
- Termux llama.cpp OpenAI-compatible endpoint সমর্থন

## Cloud Backend (Render)
এই রিপোর রুটে থাকা Node.js backend-এ (`server.js`, `package.json`, `public/`) Claude chat, server-side tool calling, memory ও task API আছে।

1. Render-এ New + → Blueprint নির্বাচন করে এই GitHub repository সংযুক্ত করুন।
2. Render `render.yaml` পড়ে `sonu-ai-backend` web service তৈরি করবে।
3. Environment-এ `ANTHROPIC_API_KEY` যোগ করুন। এটি Anthropic Console থেকে তৈরি করা API key; GitHub, APK বা চ্যাটে দেবেন না।
4. Deploy শেষ হলে Render service-এর HTTPS URL কপি করুন।
5. Render dashboard-এ `ACCESS_KEY`-এর generated value দেখুন/নিজে নতুন শক্তিশালী value সেট করুন।
6. Android SONU অ্যাপে ⚙ Settings খুলে Cloud Backend URL ও Access Key বসিয়ে Save করুন।

### গুরুত্বপূর্ণ: ডেটা সংরক্ষণ
এই Blueprint প্রাথমিকভাবে Render Free service ব্যবহার করে। Free service-এর local filesystem স্থায়ী নয়; deploy/restart হলে JSON memory ও task data হারাতে পারে। তাই স্থায়ী ব্যক্তিগত মেমোরি ব্যবহার করার আগে Supabase/Postgres বা Render persistent disk যুক্ত করতে হবে। Persistent disk-এর জন্য paid Render plan লাগতে পারে। কোনো paid plan অনুমোদন ছাড়া চালু করবেন না।

### API খরচ
Claude API আলাদা বিলিং/ক্রেডিট ব্যবহার করে। Sonnet 5.5 হলো ডিফল্ট মডেল; API usage-এর খরচ Anthropic-এর বর্তমান pricing অনুযায়ী হবে। Cloud AI বন্ধ থাকলে Local AI ব্যবহার করা যায়।

## Local AI (Termux)
Termux-এ Qwen GGUF মডেল দিয়ে চালান:
```bash
llama-server -m ~/personal_ai/models/Qwen3-1.7B-Q4_K_M.gguf -c 2048 -t 3 --parallel 1 --reasoning-format none --reasoning off --host 127.0.0.1 --port 8080
```
অ্যাপের Cloud URL ফাঁকা থাকলে Local AI-ই ব্যবহার হবে।

## Build APK
GitHub Actions → Build SONU APK → Run workflow। সফল হলে Artifacts থেকে `SONU-debug-APK` ডাউনলোড করে ZIP extract করে `app-debug.apk` ইনস্টল করুন।

## Security
- Anthropic API key শুধু Render Environment-এ থাকবে।
- Android app-এ শুধু Render Access Key ব্যবহার হবে।
- Public deployment-এ Access Key অবশ্যই সক্রিয় রাখুন।
- Render Free filesystem-এ ব্যক্তিগত memory/task স্থায়ী ধরে নেবেন না।
