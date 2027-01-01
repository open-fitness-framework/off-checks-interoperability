# Design: PROJ-8 Documentation of Elements and Codes

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `documentation` is built, the first block with checks; Interfaces: three checks and their definitions are provided, `dataset-description` guide names the new codes; Cross-cutting: errors, evidence and tests now name the exception for codes; records: new `docs/decisions/PROJ-8-evidence-shows-only-codes.md`, replaces `docs/decisions/PROJ-3-evidence-only-through-the-writer.md`

## A) Components
```
Plug-in (main code)
+-- documentation                  new
|   +-- key-element-documentation  share of key elements that are explained
|   +-- element-documentation      share of all elements that are explained
|   +-- code-documentation         share of the codes in use that are explained
|   +-- rules                      which element counts, which is key, what is an explanation
|   +-- gaps and hints             fixed lists of codes and sentences
+-- dataset                        adds four things to the view
|   +-- number of different values of a text, up to 20
|   +-- parts of a property that the description does not name, with their number of objects
|   +-- all forms of a name        with path and prefix, and without
|   +-- the element of a code      the column or path, if it is exactly one
+-- evidence
|   +-- shown code                 the only value that can be written, at most 50 characters
+-- definitions, manifest, service file    three entries each, pinned by digest

Tests
+-- rules, one case each           through small datasets in both formats
+-- parks and trees                packaged JAR, both formats, same result
+-- class column                   340 objects, five codes, one unknown
+-- marker in every cell           packaged JAR on the command line of the released engine
```

## B) Data Model
Nothing is stored. Each run writes one evidence file. For an undocumented code an entry has, besides its place, the member `codeInUse` with the code, and the number of objects under `measured`.

The details of a result, all whole numbers written as text:
- both measurements of elements: `explainedKeyElements`, `keyElements`, `explainedElements`, `elements`
- codes: `explainedCodes`, `codes`, `objectsWithExplainedCode`, `objectsWithoutExplainedCode`

## C) Technical Decisions
- **Three small checks over one shared evaluation** (AC-7 to AC-9): key and all elements come from the same list, so their numbers can never disagree.
- **An element counts if it contains no other element that the description names** (AC-1, EC-10, EC-11): this one rule gives two elements for an address in both formats.
- **An explanation belongs to the property, not to the single column** (AC-3): all fields of a composed value, and the property that holds a link, get the same answer. Its names in the data are those in `from`.
- **If an element serves several properties, the best explanation counts** (assumption agreed in the issue): the gap names what is missing in that one.
- **Key or not is part of the sentence of a gap** (AC-10): key gaps form groups of their own and can be read first.
- **Different values are counted by fingerprint and only up to 20** (AC-13): texts are never kept for it, and a long text does not count towards the limit of the reader.
- **A code is written only if its element says that it is one** (AC-12): the writer asks the element of the description, not the check.
- **Shares are cut after 12 decimals**, as in `attribute-completeness` of the engine (AC-7 to AC-9).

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
- **AC-12, AC-14:** the exception for codes touches the evidence writer, its marker test and five documents · **not listed**, cheaper variant: name only the place of a code without explanation
- **AC-13:** the texts of descriptive columns have to be loaded, which reading did not need so far · **not listed**, cheaper variant: no hint
- **AC-20:** parts that are not named have to be counted in GML · **not listed**, cheaper variant: list their names without numbers

## H) Consequences
At the load from the spec (up to hundreds of elements and codes) and the limits of reading (100,000 objects):
- **Memory:** unchanged; at most 20 fingerprints per text element. Within the 256 MiB of PROJ-5
- **Response time:** each of the three checks reads the data itself; the time of reading is measured again in [qa-report.md](qa-report.md)
- **Storage growth:** none
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** typed values, references and digests for definitions (AC-7 to AC-9, AC-17)
- **Candidate to move:** none. What counts as documented is a rule about spatial data and belongs here

## Decision Log
- **Decision:** the evidence can show a code, and nothing else from the data; the writer checks the kind of the element and the length | **Simpler alternative:** the check passes the code as a name | **Why not enough:** AC-12 asks that there is still no way to write another value, and names may have 256 characters (2027-01-01) → record docs/decisions/PROJ-8-evidence-shows-only-codes.md
- **Decision:** three check classes, one per definition | **Simpler alternative:** one class for all three | **Why not enough:** the ids of `docs/design-system.md` name one check per measurement (2027-01-01)
- **Decision:** the view offers all forms of a name | **Simpler alternative:** the check cuts path and prefix off | **Why not enough:** a column may contain `/` or `:`, and only `dataset` knows formats (2027-01-01)
- **Decision:** the view says "more than 20" instead of an exact number | **Simpler alternative:** count all different values | **Why not enough:** 100,000 values in hundreds of columns would fill the memory (PROJ-5 AC-29) (2027-01-01)
- **Decision:** the code is a member of its own, `codeInUse` | **Simpler alternative:** put it into the sentence | **Why not enough:** every code would be a group of its own, and only 100 groups are listed (2027-01-01)

## Implementation
Built as designed. In detail:
- Booleans are of the kind `text` (PROJ-4 AC-16), so they can get the hint `LOOKS_LIKE_CODES`. A column with the codes of a link (`via`) never gets it.
- For a composed value the names of all its fields count as names.
- A geometry that is left out inside a partly described property gives one hint, not one for each of its inner elements.
- The marker test runs a table and a GML file with a marker in every cell and attribute. Only the marker in the code column is found, in the evidence and nowhere else.
