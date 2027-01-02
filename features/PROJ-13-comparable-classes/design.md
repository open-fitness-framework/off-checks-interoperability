# Design: PROJ-13 Comparable Classes at Crossings

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `crossing` also has the check of classes, `dataset` also gives the code of a line, `evidence` also shows the shared code of a side; Data and state: the planned entry "shared classes" goes, because the pinned model has them; Interfaces: new check `comparable-crossing-classes` with its definition; Cross-cutting: "Shares" names the exception that `total` counts gaps, "Nothing to measure" and "Links that cannot be converted" also name the new check; records: no new one, `docs/decisions/PROJ-8-evidence-shows-only-codes.md` and `docs/decisions/PROJ-12-one-way-to-find-ends-at-a-crossing.md` extended for the second check of crossings

## A) Components
```
Plug-in (main code)
+-- crossing
|   +-- common frame             the steps that both checks of crossings share, in the same order
|   +-- connected-crossings      as before, now on the common frame
|   +-- comparable-crossing-classes   new check
|   +-- roles of the model       also finds the property with the address of the code list
|   +-- shared codes             what a code of the data means by the pinned model
|   +-- network                  an end near a crossing also knows the class of its link
|   +-- comparison of classes    the two links of a crossing, a gap for each side, a hint if they differ
+-- dataset
|   +-- lines                    also the code of a line, and what the description maps it to
+-- evidence                     a side can show a shared code

Plug-in (resources)
+-- definition 0.1, plug-in manifest, list of checks

Tests
+-- rules and edge cases; Auria and Borea and their variants
+-- packaged JAR through the engine; released engine: a marker in the data never gets out
+-- size: the two networks of PROJ-12 with a class on each link
```

## B) Data Model
**While the check runs**, each end near a crossing also keeps the class of its link: the code in use (at most 50 characters) and the shared code, if there is one. Nothing is kept for other links.

**Result:** value, and in the details `comparableCrossings`, `crossings` and `equalClassCrossings`.

**A gap** has the crossing as its place and exactly one side, the one that is the cause: for `ROAD_MISSING` its folder, otherwise folder, file, object type and address of the link. `CLASS_NOT_EXPLAINED` also has the code in use.

**The hint `CLASS_DIFFERS`** has the crossing and both links, each with its shared code.

Nothing is stored.

## C) Technical Decisions
- **The property is found by the address of its code list in the pinned model** (AC-2). As for the other properties of links, only the top of the model is looked at.
- **What a code means is decided with the pinned model alone** (AC-5, EC-4). From the description only the mapping is used. If a code is mapped to a listed one, that is its meaning; otherwise it has one if it is listed itself.
- **The mapping may write a listed code with or without the address of the list**, as descriptions already do. A code in the data must be written exactly as in the list, as in `code-documentation`.
- **Two links for each crossing** (AC-4): the nearest pair on both main networks. Without such a pair, each side has its end nearest to the crossing, on the main network if there is one (confirmed in the issue).
- **Evidence counts gaps, value and details count crossings** (AC-7, AC-8, EC-1; option A in the issue): with two gaps at one crossing, `total` is larger than the number of crossings. Definition, architecture and design system say so.
- **Several different codes on one link are no class** (EC-2), on the link itself as well as through linked objects.
- **The same problems get the same answers in the same order as in `connected-crossings`** (AC-3), because both use the same steps.

## D) Dependencies
- No new packages

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-14, two networks with 100,000 links each:** the class is looked at only for ends near a crossing, and its meaning is found in one step · listed in the spec
- **AC-5, the pinned model decides:** the copy next to the data cannot be used, although its codes are already known · **not listed**, cheaper variant: trust the copy (against a decision in force)
- **AC-8, a gap for each side:** counts of evidence and crossings differ · **not listed**, cheaper variant: one gap for each crossing (option C in the issue, not chosen)

## H) Consequences
At the load from the spec (two networks with 100,000 links each, 1,000 crossings):
- **Memory:** within 256 MiB of heap (AC-14)
- **Response time:** about that of `connected-crossings`, far below 120 s; measured in [qa-report.md](qa-report.md)
- **Storage growth:** none; the evidence is at most 16 MiB per run
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** references to pinned files and strict JSON (AC-1), typed values (AC-7)
- **Candidate to move:** none. Measuring spatial data belongs here by the placement rule

## Decision Log
- **Decision:** a common frame for both checks of crossings | **Simpler alternative:** copy the steps into the new check | **Why not enough:** AC-3 demands the same answers; two copies would drift apart (2027-01-02)
- **Decision:** the request for lines also names the property with the code | **Simpler alternative:** read the classes in a second pass | **Why not enough:** each network would be read twice (AC-14), and the record of PROJ-12 says to extend the request (2027-01-02)
- **Decision:** the view hands over the code and its mapping, `crossing` decides on the meaning | **Simpler alternative:** use the meaning that the view already has for codes | **Why not enough:** that one follows the copy of the model next to the data (AC-5, record of PROJ-23) (2027-01-02)
- **Decision:** the shared code is a member of a side | **Simpler alternative:** both codes in the sentence of the hint | **Why not enough:** each pair of codes would be a group of its own, and no code may be in a sentence (AC-9, record of PROJ-8) (2027-01-02)
- **Decision:** a pinned model whose property lists no codes gives `MODEL_UNUSABLE` | **Simpler alternative:** let every class count as not explained | **Why not enough:** the evidence would blame the data for a model that cannot decide (AC-2, AC-5) (2027-01-02)

## Implementation
Built as designed. In detail:
- Numbers in the details: `comparableCrossings`, `crossings`, `equalClassCrossings`.
- A code that the pinned model lists as standing for nothing (`x-ogc-nullValues`) is no class and gives `CLASS_MISSING`, also if the copy next to the data leaves that out.
- The hints of `connected-crossings` about separate parts and links without ends appear here too, because they explain which link is compared and why one is missing.
- The large test networks of PROJ-12 now have a class on each link, and both checks are measured with them.
- The release scripts count one more definition.
