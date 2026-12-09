# SONU Personal AI

সোনু হলো Android ফোনের জন্য তৈরি বাংলা Personal AI Assistant।

## প্রথম সংস্করণ
- বাংলা টেক্সট চ্যাট
- Android Speech Recognition দিয়ে বাংলা ভয়েস ইনপুট
- Android Text-to-Speech দিয়ে উত্তর শোনানো
- ফোনের Termux-এ চলা স্থানীয় llama.cpp সার্ভারের সঙ্গে সংযোগ

## ব্যবহার
1. Termux-এ Qwen GGUF মডেল দিয়ে llama-server চালু করুন।
2. সার্ভারটি `127.0.0.1:8080` ঠিকানায় চালু রাখুন।
3. SONU অ্যাপ খুলে প্রশ্ন লিখুন অথবা মাইক্রোফোন বোতাম চাপুন।

## APK
GitHub Actions-এর **Build SONU APK** workflow Debug APK তৈরি করে এবং `SONU-debug-APK` artifact হিসেবে প্রকাশ করে।

**গুরুত্বপূর্ণ:** প্রথম সংস্করণে AI মডেল APK-র মধ্যে নেই। ফোনে Termux-এর llama-server আলাদাভাবে চালু রাখতে হবে। Speech Recognition Android-এর উপলভ্য পরিষেবা ব্যবহার করে; এর জন্য ইন্টারনেট লাগতে পারে।
