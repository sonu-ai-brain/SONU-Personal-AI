# SONU Master Upgrade Plan

**Package date:** 2026-12-17  
**Source branch:** `feature/sonu-premium-personal-ai-20261216`  
**Package branch:** `release/sonu-master-upgrade-render-20261217`  
**Purpose:** Preserve the planned architecture, implemented capabilities, operational boundaries, and deployment sequence.

## Product goal
SONU is an Android-first, Bengali-first personal AI assistant with Cloud and Local modes. The intended experience is natural, context-aware conversation, useful memory, grounded knowledge retrieval, voice interaction, and permission-based actions. SONU is software; it must not claim to be human or to literally feel emotions.

## Architecture
- Android app: Java Android client, text/voice UX, local model connectivity, reminders, app actions and status display.
- Backend: Node.js 20+ / Express on Render.
- Cloud AI: Google Gemini through backend-only credentials.
- Database: Supabase PostgreSQL REST endpoints for memories, tasks and Knowledge Base metadata/chunks; Supabase Storage for original uploaded documents.
- Local AI: Qwen GGUF served by llama.cpp from Termux/OpenAI-compatible local endpoint.
- Web research: backend search providers and source-page verification; use only for current/external questions or explicit user request.
- Authentication: app sends backend shared secret using `x-access-key`.

## Planned capability areas
1. Bengali-first multilingual conversation (Bengali, English, Hindi).
2. Intent and context understanding across multi-turn conversations.
3. Conversational roles: companion/listener, teacher, adviser, execution coach and operator.
4. Tentative emotion cues with uncertainty; no diagnosis or claims of human feelings.
5. Long-term personal memory with user correction/deletion controls.
6. Task/reminder creation only after explicit consent.
7. Knowledge Base ingestion, file inventory, named-file reading and semantic retrieval.
8. Strict Knowledge Base routing: named-file and KB-only questions must not silently fall back to web search.
9. Cloud Gemini and on-device Qwen modes with honest status and capability disclosure.
10. Voice input/output and hands-free turn handling.
11. Evidence-based web research with source URLs and uncertainty.
12. Permission-based actions and truthful completion reporting.
13. Avatar/UI, Live Activity, progress/status display and navigation.
14. Privacy, security, backup, observability and failure recovery.

## Evidence-backed implementation notes
The inspected premium branch contains:
- Backend imports for `buildHumanityPolicy` and `hasTaskCreationConsent`.
- A human-conversation policy module and tests for role/emotion cues.
- Goal-planning consent helper and tests.
- Knowledge Base module, upload/extraction logic, PDF/DOCX support and Knowledge Base tests.
- Android LocalKnowledgeAnswer / LocalGeneralKnowledgeAnswer and tests.
- Android request routing and ReminderScheduler tests.
- Backend checks workflow and Render Blueprint.
- Supabase migration for Knowledge Base search whitespace/tokenization.

Historical user-reported device checks: Cloud/Local switching, voice input/output, notifications, WhatsApp launch and Live Activity card/detail view had previously been reported working. Treat these as historical user reports, not a fresh run from this package.

## Not represented as completed without further evidence
- Frontier-model availability and cost verification.
- Full end-to-end emotion/context quality evaluation.
- Full production database backup/restore rehearsal.
- Fresh live Render deployment and post-deploy integration checks.
- Final signed update APK build and certificate verification.
- Current release signing secret validity.

## Non-negotiable safeguards
- Preserve package ID `com.sonu.assistant`, established release certificate and version continuity.
- Do not reset, truncate, replace or delete Supabase data.
- Do not expose API keys, database secrets, access keys or signing passwords in repository files.
- Do not claim health configuration proves database reads/writes work.
- Keep the currently deployed Render branch unchanged until the candidate is reviewed and explicitly approved.
- Do not deploy a new model or paid service without access, quota and cost verification.
