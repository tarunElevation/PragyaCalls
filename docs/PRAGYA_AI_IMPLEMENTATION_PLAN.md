# Pragya AI implementation plan

This document tracks the requested Pragya AI work. It is not a claim that these features are already implemented.

## Compatibility constraints
- Keep namespace and applicationId: `com.pragya.calls`.
- Keep the existing production signing key unchanged.
- Keep Android framework APIs permission-gated and user initiated.
- Do not place provider credentials in the APK, source tree, or public repository.

## Requested features
1. Hindi/English AI assistant chat.
2. Voice commands for calls and messages, with explicit confirmation before action.
3. SMS and URL scam warnings, retaining the current offline rule checks as a first layer.
4. Three short suggested replies.
5. Message summaries and translation.
6. Message rewriting: polite, short, and formal.
7. SMS-derived reminders for bills, appointments, and deliveries.
8. SMS categories: personal, OTP, bank, promotions, and spam.
9. Post-call spoken notes, summaries, and reminders.
10. Call insights: missed follow-ups and suggested callbacks.
11. Explainable spam risk based on reports and call patterns.
12. Smart contact search and duplicate-merge suggestions (never merge without user approval).

## Delivery order
- Stage A: app identity and compatibility-safe foundation.
- Stage B: assistant chat through a separately deployed authenticated backend.
- Stage C: voice actions with a confirmation screen and explicit user action.
- Stage D: SMS safety, categorization, replies, summary, translation, and rewriting.
- Stage E: reminders, call notes, call insights, spam explanations, and contact suggestions.

## Privacy and platform safeguards
- Ask for clear, contextual consent before sending SMS, contacts, call notes, or other private content to a cloud AI service.
- Prefer on-device processing when practical; disclose when cloud processing is used.
- Keep SMS and call-log access limited to the app's core, user-visible functions and comply with Google Play default-handler and permission declarations.
- Never auto-send an SMS, place a non-emergency call, delete a contact, or merge contacts without a final user confirmation.
- Do not claim voice cloning/deepfake detection or any other capability that has not been implemented and validated.
- Add tests for parsing, classification, consent, and action-confirmation paths.

## Backend prerequisite
A production AI provider and server-side secret are not configured by this repository change. Before enabling cloud AI, deploy an authenticated HTTPS or Firebase callable endpoint, store the provider key only in server-side secret storage, add abuse/rate limits, and define retention/deletion rules. The Android client must fail closed with a clear unavailable message until that endpoint is configured.
