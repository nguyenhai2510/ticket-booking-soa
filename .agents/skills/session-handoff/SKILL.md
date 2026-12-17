---
name: session-handoff
description: Maintain the project HANDOFF.md when ending or interrupting work, and use it to resume a new project session without losing context.
---

# Session handoff

Maintain the root `HANDOFF.md` as the latest Vietnamese handoff snapshot, not an append-only history. Use this skill when a project session ends, is interrupted, or needs a handoff; at the start of a session read the handoff as instructed by `AGENTS.md`.

Before writing, inspect the actual branch, latest commit, working tree and relevant plan. Check the GitHub progress board and sprint issue when accessible; distinguish remote observations from local changes and flag any mismatch. Inspect runtime or test status only when relevant and label the observation time. Preserve existing user changes and do not start the next task unless the latest user request authorizes it.

Update the agreed sections: handoff time/branch/commit/sync; new-session checklist; project and sprint state; work completed; tests and their environment, simulations and gaps; unfinished work and risks; prioritized next steps with acceptance criteria; pre-existing and new local changes plus runtime status; decisions and links. Keep it concise and link `plan.md`, project specs and relevant issues rather than duplicating history. State clearly when a result, migration, commit or push has not occurred or cannot be verified.

Do not include passwords, OTPs, API keys, tokens or real bank account numbers. Commit or push only when permitted by the user's current or prior instructions; handoff creation itself does not authorize unrelated external changes. If interrupted unexpectedly, the previous snapshot may be stale, so write at meaningful handover points as well as when the user ends a session.
