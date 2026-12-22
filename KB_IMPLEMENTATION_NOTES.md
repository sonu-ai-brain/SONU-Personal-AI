# Knowledge Base Implementation - Backend Complete

## ✅ সম্পন্ন কাজ (Backend)

### 1. Database Schema (SQL Migration)
- **ফাইল:** `backend/migrations/20261222_knowledge_base.sql`
- **টেবিল:**
  - `sonu_documents` — প্রতিটি আপলোড করা ডকুমেন্টের মেটাডেটা
  - `sonu_document_chunks` — সার্চয��গ্য ছোট টেক্সট অংশ (১৬০০ অক্ষর)
- **নিরাপত্তা:** Row-Level Security সক্রিয়; শুধু service_role অ্যাক্সেস
- **স্থাপন:** Supabase SQL Editor-এ এই স্ক্রিপ্ট চালাতে হবে

### 2. Backend API Endpoints
**ফাইল:** `backend/server.js`

#### নতুন REST endpoints:
- `GET /api/documents` — সংরক্ষিত ডকুমেন্টের তালিকা
- `POST /api/documents` — নতুন ডকুমেন্ট যোগ (টেক্সট + মেটাডেটা)
- `DELETE /api/documents/:id` — ডকুমেন্ট ও তার chunks মুছে ফেলা

#### নতুন সার্ভার ফাংশন:
- `chunkDocumentText(text)` — টেক্সটকে overlapping chunks-এ ভাগ করে
- `kbInsertDocument(title, fileType, content, sourceNote)` — ডকুমেন্ট + chunks সংরক্ষণ
- `kbSearchChunks(query, limit)` — query terms দিয়ে সবচেয়ে প্রাসঙ্গিক chunks খোঁজে

#### সীমা:
- ডকুমেন্ট সর্বোচ্চ: ৩০০,০০০ অক্ষর (~১০০+ পৃষ্ঠা)
- Chunk আকার: ১,৬০০ অক্ষর (paragraph/sentence boundary-তে ভাগ)
- সর্বোচ্চ chunk প্রতি ডকুমেন্ট: ৪০০

### 3. AI Agent Tool Integration
**ফাইল:** `backend/server.js`

#### নতুন agent tool: `search_knowledge_base`
- **বর্ণনা:** ব্যবহারকারীর সংরক্ষিত ডকুমেন্ট থেকে তথ্য খোঁজে
- **Input:** `query` (string) — খোঁজার বিষয়
- **Output:** প্রাসঙ্গিক chunks ডকুমেন্ট নাম সহ, অথবা "কিছু পাওয়া যায়নি"

#### System Instruction-এ KB-first routing নিয়ম:
```
📚 Knowledge Base নিয়ম:
- "আমার ফাইলে", "আমার ডকুমেন্টে", "KB থেকে" → search_knowledge_base ব্যবহার
- KB প্রশ্নে search_web নিষিদ্ধ
- KB-এ না পেলে স্পষ্ট বলবে; ওয়েবে সার্চ করার জন্য জিজ্ঞেস করবে না
- আলাদা অনুরোধে "ওয়েবে যাচাই করো" বললে search_web অনুমোদিত
```

#### `search_web` টুলের description আপডেট:
"Knowledge Base-এর প্রশ্নে এটি ব্যবহার করা যাবে না—শুধু লাইভ ওয়েব তথ্য, খবর বা বর্তমান ঘটনার জন্য।"

---

## 🔄 পরবর্তী ধাপ: Android App (টাস্ক ৪)

### Android-এ যা যোগ করতে হবে:
1. **Knowledge Base স্ক্রিন:**
   - ফাইল নির্বাচক (PDF, DOCX, TXT, HTML, MD)
   - টেক্সট extract করা (Android libraries)
   - Backend-এ POST `/api/documents`
   - ডকুমেন্ট তালিকা দেখানো (GET `/api/documents`)
   - ডিলিট বাটন (DELETE `/api/documents/:id`)

2. **Text Extraction Libraries (Android):**
   - **PDF:** Apache PDFBox Android বা iText
   - **DOCX:** Apache POI Android
   - **TXT/HTML/MD:** built-in `FileReader`

3. **Menu Navigation:**
   - বিদ্যমান MainActivity-তে KB স্ক্রিন যোগ
   - Menu থেকে পৌঁছানোর পথ

4. **Chat UI Enhancement:**
   - KB থেকে উত্তর এলে সোর্স ডকুমেন্ট নাম দেখানো

---

## 🚀 স্থাপন নির্দেশিকা

### ধাপ ১: Supabase-এ টেবিল তৈরি
1. Supabase Dashboard → SQL Editor
2. `backend/migrations/20261222_knowledge_base.sql` পেস্ট করুন
3. Run করুন

### ধাপ ২: Backend Deploy (Render)
1. এই পরিবর্তনগুলো GitHub-এ push করুন
2. Render স্বয়ংক্রিয়ভাবে নতুন build deploy করবে
3. Health check: `curl https://your-backend.onrender.com/api/health`

### ধাপ ৩: Android App যোগ করুন
(টাস্ক ৪-এ বিস্তারিত)

---

## 🧪 টেস্টিং

### Backend API টেস্ট (curl):
```bash
# ডকুমেন্ট যোগ
curl -X POST https://your-backend.onrender.com/api/documents \
  -H "x-access-key: YOUR_ACCESS_KEY" \
  -H "Content-Type: application/json" \
  -d '{
    "title": "Test Document",
    "file_type": "txt",
    "content": "এটি একটি পরীক্ষা ডকুমেন্ট। এখানে কর্মশিক্ষা সম্পর্কে তথ্য আছে।",
    "source_note": "Manual test"
  }'

# তালিকা দেখা
curl https://your-backend.onrender.com/api/documents \
  -H "x-access-key: YOUR_ACCESS_KEY"
```

### Agent Tool টেস্ট:
Chat-এ প্রশ্ন করুন: "আমার ডকুমেন্টে কর্মশিক্ষা সম্পর্কে কী লেখা আছে?"

---

## 📝 কোড পরিসংখ্যান
- **SQL:** ৪৭ লাইন (migration)
- **Backend JS:** ~১৩০ লাইন নতুন কোড (endpoints + chunking + search + tool)
- **System Instruction:** ১টি নতুন নিয়ম paragraph
- **Syntax Check:** ✓ পাস

---

## ⚠️ সীমাবদ্ধতা (বর্তমান বাস্তবায়ন)
1. **সার্চ পদ্ধতি:** সরল keyword matching (Supabase ilike)
   - **ভবিষ্যত উন্নতি:** pgvector embedding search
2. **ফাইল স্টোরেজ:** শুধু extracted টেক্সট সংরক্ষিত, মূল ফাইল নয়
   - **ভবিষ্যত উন্নতি:** Supabase Storage integration
3. **Language:** বাংলা + ইংরেজি keyword; অন্য ভাষায় সীমিত
4. **Chunk overlap:** বর্তমানে নেই; পরে যোগ করা যাবে

---

## 🎯 সাফল্যের মানদণ্ড (টাস্ক ১-৩)
- [x] SQL migration ফাইল তৈরি ও validated
- [x] Backend endpoints implement ও syntax check পাস
- [x] Agent tool `search_knowledge_base` যোগ ও runTool-এ integrate
- [x] System instruction-এ KB-first routing নিয়ম
- [x] `search_web` tool description আপডেট (KB নিষিদ্ধ)
- [ ] Android KB স্ক্রিন (টাস্ক ৪ — pending)
