# SONU Development Roadmap

This roadmap is the working plan for developing SONU into a reliable Android-first personal AI assistant. Status labels distinguish previously user-reported tests from features that still need a fresh audit.

## Guardrails

- Do not modify Facebook or YouTube OAuth, tokens, permissions, callback URLs, or related UI until the owner explicitly resumes that work.
- Do not change Supabase schema, data, owner IDs, or secrets as part of unrelated work.
- Do not replace or uninstall the user's currently installed APK.
- Never commit API keys, access keys, OAuth secrets, database credentials, or signing material.
- Keep changes small, reviewable, and build-tested. Do not describe a feature as verified until the relevant test has actually passed.

## Baseline reported by the owner

The owner previously reported successful use of Bengali chat, Cloud/Local AI switching, persistent memory, task management, Android reminder notifications, calculator/torch/camera commands, tap-to-speak, and hands-free voice. These are historical user-reported results, not a substitute for regression tests against the current main branch and device.

## Workstreams and priorities

### P0 — Reliability and regression baseline
- [ ] Confirm current main-branch build and artifact.
- [ ] Verify backend health and authenticated API behavior.
- [ ] Test Gemini request/response, error handling, timeout and rate-limit behavior.
- [ ] Test Supabase memory/task read, create, update, delete, and persistence after restart.
- [ ] Test Cloud-to-Local fallback and Local-only mode.
- [ ] Test Android permission denial, notification scheduling, reboot rescheduling, and duplicate reminder handling.
- [ ] Add automated tests for pure backend utilities and API contracts where practical.

### P1 — AI brain and agent execution
- [ ] Define a clear intent/action schema for chat, research, memory, tasks, calculations, and Android actions.
- [ ] Validate tool arguments and tool outputs before execution.
- [ ] Add bounded execution budgets, timeouts, cancellation, and safe retries.
- [ ] Prevent repeated or conflicting tool calls.
- [ ] Ask for confirmation before destructive, external, financial, or irreversible actions.
- [ ] Report partial completion and failures truthfully.

### P2 — Memory and context
- [ ] Verify owner-scoped database access and persistence.
- [ ] Add explicit memory categories, source, timestamps, and confidence where appropriate.
- [ ] Support safe memory correction and deletion.
- [ ] Retrieve only relevant memories and expose why a memory was used when useful.
- [ ] Add backup/export and restore plan before changing storage behavior.

### P3 — Live research
- [ ] Test every configured search provider independently from the deployed Render environment.
- [ ] Add provider health/latency/failure metrics and deterministic fallback order.
- [ ] Preserve source URL, title, publication date, and retrieval time.
- [ ] Verify that summaries are grounded in readable source pages.
- [ ] Clearly distinguish current facts, historical facts, and unverified claims.

### P4 — Voice and Android automation
- [ ] Regression-test Bengali and English speech recognition and text-to-speech.
- [ ] Test hands-free conversation window, wake behavior, interruptions, and battery usage.
- [ ] Inventory each Android action, its required permission, confirmation policy, and fallback.
- [ ] Test actions on the actual Android device; do not infer success from code alone.
- [ ] Document Android background execution and battery-optimization limitations.

### P5 — App experience
- [ ] Audit current screens and navigation before redesign.
- [ ] Build dedicated Home, Chat, Voice, Memory, Tasks, Research, and Settings surfaces.
- [ ] Add clear Cloud/Local mode and connection status.
- [ ] Show tool progress, source links, errors, and task completion state.
- [ ] Keep accessibility, small-screen layout, and Bengali text rendering in scope.

### P6 — Security and operations
- [ ] Review authentication, rate limits, request size limits, and log redaction.
- [ ] Confirm secrets exist only in server-side environment variables.
- [ ] Verify database access policies and owner isolation.
- [ ] Add health checks that distinguish configuration from real dependency connectivity.
- [ ] Define backup, recovery, retention, and deletion procedures.
- [ ] Review dependency updates and build signing configuration.

### P7 — Proactive personal agent
- [ ] Add user-configured scheduled briefings and recurring workflows.
- [ ] Add multi-step plans with checkpoints and cancellation.
- [ ] Require explicit opt-in for proactive notifications and background actions.
- [ ] Keep an auditable history of actions and outcomes.

## Definition of done

A feature is complete only when:
1. Its intended behavior and permission boundary are documented.
2. Relevant automated checks pass.
3. The Android APK/backend build succeeds where applicable.
4. The real integration or device test passes.
5. Failure behavior is tested and reported honestly.
6. Existing unrelated integrations and stored data remain intact.

## Immediate next actions

1. Finish the baseline build verification after the documentation-only commits.
2. Inspect the backend health and API route contracts without exposing secrets.
3. Create a regression checklist for memory/tasks, Cloud/Local switching, web research, and Android reminders.
4. Fix the highest-impact verified defect in isolation, then build and test again.
