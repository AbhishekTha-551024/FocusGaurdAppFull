---
name: task-brief
description: Turns a rough feature idea, bug, redesign or optimization goal into a complete, structured task prompt for an AI coding agent (goal, scope, DO NOT list, phases, measurable acceptance, gates, report format). Use whenever the user wants to write, improve or reuse a prompt for the editor, plan a feature, or says "make a prompt for", "write the task", "turn this into a prompt", even if they only describe the idea.
---

# Task Brief

Produce ONE task brief the agent can run in a fresh chat. The brief must not repeat what AGENTS.md already says.

## Process
1. Read AGENTS.md and docs/PROTECTIONS.md.
2. If the idea is unclear, ask at most 3 short questions. Otherwise state assumptions in one line each and continue.
3. If the idea contains more than one big job, split it into separate briefs (one task per chat) and say so.
4. Write the brief with these sections:
   - **GOAL:** one sentence.
   - **CONTEXT:** only task-specific facts (files, current behavior, error text).
   - **SCOPE:** the only things to change.
   - **DO NOT:** things that are out of scope or forbidden, including protections that could be touched.
   - **PHASES:** small numbered steps, each ending in a checkpoint or commit. Measure/baseline first when performance or bugs are involved.
   - **ACCEPTANCE:** measurable criteria with numbers, not adjectives.
   - **TESTS AND GATES:** which gates run (/run-gates) and the edge cases to try.
   - **REPORT FORMAT:** short, with one table.
   - **MANUAL STEPS FOR ME:** what only a human can do, batched into one list.
5. Privacy-sensitive features (typed text, URLs, search, personal data) must include the privacy rules from AGENTS.md and a test plan that avoids real sensitive content.
6. Save the result to docs/prompts/<task-name>.md and keep it under 80 lines.

## Rules
- Prefer numbers over words like "fast" or "smooth".
- Never ask the agent to do routine confirmations; ask it to decide and note assumptions.
- No invented APIs, packages or file names. Mark anything uncertain as "verify first".
