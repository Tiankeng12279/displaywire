# Domain Docs

How the engineering skills should consume this repo's domain documentation when exploring the codebase.

**Layout: multi-context** (confirmed when this repo was initialized). There is no single repo-root `GLOSSARY.md`; each sub-project keeps its own, and a root `GLOSSARY-MAP.md` points at them.

## Before exploring, read these

- **`GLOSSARY-MAP.md`** at the repo root: it points at one `GLOSSARY.md` per context. Read each one relevant to the topic.
- **`docs/adr/`** at the repo root: system-wide decisions. Read ADRs that touch the area you're about to work in.
- **`<context>/docs/adr/`**: context-scoped decisions (this repo's contexts are top-level directories, e.g. `displaywire/docs/adr/`). Check these too when working inside a context.

Contexts today:

- `displaywire/` — the mod itself; it already owns `docs/`. Word-table and ADRs for mod behaviour go here.
- `ref/`, `reports/`, `_work/`, `_deps/` — reference material, bug reports and build workspaces. No glossary of their own unless real terms get written down for them later.

If any of these files don't exist, **proceed silently**. Don't flag their absence; don't suggest creating them upfront. `GLOSSARY-MAP.md` and the per-context `GLOSSARY.md` files are deliberately **not** created at init time: they get created the first time a term is actually resolved, and the root `GLOSSARY-MAP.md` then points at them. The `/domain-modeling` skill (reached via `/grill-with-docs` and `/improve-codebase-architecture`) owns that lazy creation.

## File structure

Multi-context repo (this one):

```
/
├── GLOSSARY-MAP.md                    ← created with the first glossary entry
├── docs/adr/                          ← system-wide decisions
├── displaywire/
│   ├── GLOSSARY.md                    ← created with the first mod-domain term
│   └── docs/adr/                      ← context-specific decisions
└── (further contexts follow the same shape: <context>/GLOSSARY.md + <context>/docs/adr/)
```

## File names (old names are retired)

The skills only read `GLOSSARY.md` and `GLOSSARY-MAP.md`. Older `CONTEXT.md` / `CONTEXT-MAP.md` files are superseded: if one ever turns up, rename it to `GLOSSARY.md` / `GLOSSARY-MAP.md` and fix the old names in this file too. (Checked at init: neither old name exists in this repo.)

## Use the glossary's vocabulary

When your output names a domain concept (in an issue title, a refactor proposal, a hypothesis, a test name), use the term as defined in the relevant context's `GLOSSARY.md`. Don't drift to synonyms the glossary explicitly avoids.

If the concept you need isn't in the glossary yet, that's a signal: either you're inventing language the project doesn't use (reconsider) or there's a real gap (note it for `/domain-modeling`).

## Flag ADR conflicts

If your output contradicts an existing ADR, surface it explicitly rather than silently overriding:

> _Contradicts ADR-0007 (event-sourced orders), but worth reopening because…_
