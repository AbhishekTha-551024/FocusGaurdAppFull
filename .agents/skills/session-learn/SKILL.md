---
name: session-learn
description: Captures solved Android/OEM quirks, build fixes, and recurring FocusGuard patterns into concise markdown notes under docs/learnings/ so future agent sessions do not repeat the same mistake. Use when a tricky bug or OEM-specific behavior (e.g. Vivo V2355) is resolved, or when the user says "save this learning".
---

# Session Learn

Save only verified, reusable lessons — never raw logs, secrets, or speculative theories.

## When to Save
- An OEM-specific behavior (e.g., Vivo / OriginOS / FuntouchOS background or accessibility quirk) was confirmed on device.
- A non-obvious build, Hilt, Room, or Compose issue took multiple attempts to solve.
- The user corrected an agent's assumption about FocusGuard's architecture or protections.

## Format
Create or update a short file at `docs/learnings/<topic-slug>.md` (max 25 lines):
```markdown
# <Short Title>
- **Context:** where it happened (module/device/Android version).
- **Problem:** what failed and why.
- **Verified Fix:** exact pattern or command that worked.
- **Rule to Remember:** one-line guardrail for future tasks.
```

## Rules
- Never store real `support.master.secret`, device serials, or sensitive user/URL data.
- Keep `AGENTS.md` under 70 lines; put detailed learnings in `docs/learnings/`, not in `AGENTS.md`.
