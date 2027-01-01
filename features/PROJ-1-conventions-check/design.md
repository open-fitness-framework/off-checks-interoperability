# Design: PROJ-1 Conventions Check

**Spec:** [spec.md](spec.md)

**Architecture impact:** none

## A) Components
```
docs/operations.md
+-- Sections 2, 3, 6, 8, 11: gaps closed
+-- Section 12 "Check by the factory": new, the record of the check
```
No user interface, no code, no build file.

## B) Data Model
Nothing is stored. The result of the check is section 12 of `docs/operations.md`: date, result, one row per checked item, and findings for later features.

## C) Technical Decisions
- **How it was compared:** briefing, PRD, stack, design system, feature map, the two other specs and the skeleton were read against the operations conventions and the deviations in section 9 (AC-1 to AC-4). Statements about neighbours (OFE, off-deploy, off-core, the template project) were checked against their documents, for OFE 0.4.0 and off-deploy 0.1.0 at exactly those tags.
- **Only gaps are changed:** decisions of `/init` keep their wording where they are complete, so the review sees what is new (AC-7).
- **No question:** no requirement contradicts "not a service" or a deviation (AC-4). The one open decision for the human, the terms of the INSPIRE code list, already belongs to PROJ-13 in the feature map; it becomes a visible step in section 11 and nothing is assumed about it (EC-1).
- **`docs/stack.md` and `.factory/setup.json` stay unchanged:** both name the same install step and the checks `format`, `verify` and `workflows`, and the Java version is 21 everywhere (EC-4).

## D) Dependencies
- No new packages

## E) Backend Needed?
No, only documents change.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- None. The spec lists no accepted cost drivers, and no criterion causes a running cost.

## H) Consequences
The spec states no load; the plug-in contains no check yet.
- **Memory, response time, storage growth:** unchanged
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (version from `pom.xml`; its code was not read, because this feature has none)
- **Reused:** nothing
- **Candidate to move:** none

## Decision Log
- **Decision:** the result is a section of `docs/operations.md` | **Simpler alternative:** only the text of the pull request | **Why not enough:** AC-8 asks for the section, and operators do not read pull requests (2027-01-01)
- **Decision:** the terms of the INSPIRE code list stay open, as a step in section 11 | **Simpler alternative:** ask now | **Why not enough:** nothing before PROJ-13 needs the answer, the feature map already gives it to that spec, and PROJ-13 is the first feature to be dropped if time runs short (2027-01-01)
- **Decision:** findings about `pom.xml` and the release are written down for PROJ-3 and PROJ-10 | **Simpler alternative:** correct them here | **Why not enough:** AC-7 allows no build files, and the release does not exist yet (2027-01-01)

## Implementation
Built as planned: `docs/operations.md` sections 2, 3, 6, 8 and 11 completed, section 12 added. No deviation from the plan.
