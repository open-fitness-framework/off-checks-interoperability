# PROJ-1: Conventions Check

**Status:** Planned
**Type:** Platform
**Created:** 2027-01-01

## Dependencies
- None

## Prerequisites (human)
- [x] The pull request with the documents and skeleton of `/init` is reviewed and merged into `main`

## User Stories
- As the project owner I want the factory to compare the briefing, PRD, stack, skeleton and operations docs against the operations conventions so that gaps are found before the checks are built.
- As the project owner I want open operations decisions as a question in the issue so that none of them are assumed silently.
- As an operator who installs the pack I want its runtime behaviour (no state, no network, no processes, use of the OFE's SQLite) documented completely so that I can decide whether to install it without reading the code.

## Out of Scope
- Building CI, release workflows or checks (PROJ-2 onwards)
- Changing code or the build
- Creating secrets or entering values (the human does that in GitHub)

## Acceptance Criteria
- [ ] AC-1: Given the repo, stack or PRD contain state (files written at runtime, caches across calls, databases), when the check is complete, then each one is listed in `docs/operations.md` section 3, or the section states "None" with a reason.
- [ ] AC-2: Given the PRD, stack or code name external dependencies (network services, schema or code list URLs), when the check is complete, then each one is either absent from the runtime or raised as a finding, because checks must not use the network.
- [ ] AC-3: Given the briefing or PRD name operational requirements, when the check is complete, then each one is mapped to a decision in `docs/operations.md` under "Additional requirements".
- [ ] AC-4: Given a requirement contradicts "not a service" or a deviation in section 9, when the check finds it, then the factory asks for the decision with options in the issue instead of making it itself.
- [ ] AC-5: Given the check is complete, when `factory-verify` runs, then every check in `.factory/setup.json` is green.
- [ ] AC-6: Given the check is complete, then `docs/operations.md` has every section filled in and no template placeholder or italic fill-in hint is left.
- [ ] AC-7: Given the factory's PR, then it only changes `docs/operations.md`, `docs/stack.md`, `.factory/setup.json` and `features/INDEX.md`, no code and no build files, and the PR body lists every change with a reason.
- [ ] AC-8: Given the check is complete, then `docs/operations.md` has a section "Check by the factory" with the date, the result and the list of checked items (state, dependencies, requirements, operating mode, deviations, secrets).

## Edge Cases
- EC-1: A decision only the human can make (e.g. terms of a code list) → question in the issue, no assumption.
- EC-2: The repo contains a secret value → report it in the PR without repeating the value, with the advice to rotate it.
- EC-3: The repo only contains the skeleton → check against briefing, PRD and `docs/stack.md`, and note that there was no check code yet.
- EC-4: `docs/stack.md` and `.factory/setup.json` contradict each other → align `setup.json` with the documented decision; ask if it is unclear.

## Technical Requirements (optional)
- Basis is the guide `conventions/README.md` of the Software Factory, read together with the deviations in `docs/operations.md` section 9.
- There is intentionally no `.factory/delivery.json` and no `delivery.yml`.

## Open Questions
- [ ] _none_

## Product Decisions
- Adapted from the platform template to a check plug-in, as in `off-checks-inspire-tn` (2027-01-01).
