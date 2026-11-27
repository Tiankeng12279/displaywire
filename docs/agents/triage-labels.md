# Triage Labels

The skills speak in terms of five canonical triage roles. This file maps those roles to the actual label strings used in this repo's issue tracker.

| Label in mattpocock/skills | Label in our tracker | Meaning                                  |
| -------------------------- | -------------------- | ---------------------------------------- |
| `needs-triage`             | `needs-triage`       | Maintainer needs to evaluate this issue  |
| `needs-info`               | `needs-info`         | Waiting on reporter for more information |
| `ready-for-agent`          | `ready-for-agent`    | Fully specified, ready for an AFK agent  |
| `ready-for-human`          | `ready-for-human`    | Requires human implementation            |
| `wontfix`                  | `wontfix`            | Will not be actioned                     |

When a skill mentions a role (e.g. "apply the AFK-ready triage label"), use the corresponding label string from this table.

Edit the right-hand column to match whatever vocabulary you actually use.

## Wayfinder labels

Used by `/wayfinder` and by the deck. Names, colors and descriptions are the canonical ones (single source: the deck's `canonical-labels` contract) — keep them verbatim.

| Label                  | Color     | Meaning                                                          |
| ---------------------- | --------- | ---------------------------------------------------------------- |
| `wayfinder:map`        | `8b5cf6`  | The map issue — owns Notes / Decisions-so-far / Fog               |
| `wayfinder:research`   | `0ea5e9`  | Research ticket                                                  |
| `wayfinder:prototype`  | `f59e0b`  | Prototype ticket                                                 |
| `wayfinder:grilling`   | `9D7CD8`  | Open decision / discussion ticket (drives the deck's discuss action) |
| `wayfinder:task`       | `10b981`  | Task ticket                                                      |

## Everything else

No other labels are required by the skills. Add repo-specific labels freely when a skill's rules call for one, but don't make any of them mandatory.
