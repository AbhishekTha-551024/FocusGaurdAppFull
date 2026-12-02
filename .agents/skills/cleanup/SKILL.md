---
name: cleanup
description: Remove dead code, unused imports, commented-out code, and clutter from the files changed in the current task without changing behavior.
---

# Cleanup

1. List the files changed in this task (`git diff --name-only` against the base branch). Work only in those files.
2. Remove unused imports, unused functions/classes/resources/strings, commented-out code, duplicate logic, and leftover debug code.
3. Do not change behavior, names of public APIs, or anything outside those files.
4. Build, then run unit tests scoped to the touched code.
5. Report in at most 8 lines: what was removed (file + item), test result, anything you were unsure about and left alone.
6. Commit separately with the message `chore: cleanup`.
