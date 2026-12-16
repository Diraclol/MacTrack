---
name: schedule
description: Prepare at most one MacTrack order from an explicitly selected backlog item.
schedule: "When the user explicitly requests scheduling for a specific MacTrack backlog ID."
---

# Schedule MacTrack work

Read `.noodle/mise.json`, the selected entry in `docs/BACKLOG.md`, and the
current state in `docs/MACTRACK_STATE.md`. Use `noodle schema orders` for the
output format.

Write `.noodle/orders-next.json` with one `execute` stage for the requested ID
when the work is ready and fits one buildable step. Use the backlog ID as the
order ID and include the evidence that makes it ready. If the user has selected
no item, or the request needs a product decision, write an empty orders array.
For a selected item that needs user action, include its ID in `action_needed`.
