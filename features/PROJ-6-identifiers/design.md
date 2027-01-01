# Design: PROJ-6 Identifier Completeness and Uniqueness

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `identifier` is built, with two checks; `dataset` goes through the identifiers of all object types at once and adds the prefix; `evidence` counts one occurrence for several objects and calculates shares; Interfaces: the first checks and definitions, the member `prefix` of the dataset description; Cross-cutting: nothing to measure gives the same answer in every check; records: new `docs/decisions/PROJ-6-identifiers-with-prefix-from-the-view.md`

## A) Components
```
Plug-in (main code)
+-- identifier                   new
|   +-- completeness             check and definition identifier-completeness 0.1
|   +-- uniqueness               check and definition identifier-uniqueness 0.1
|   +-- shared frame             configuration, reading, invalid input, nothing to measure, value
+-- description
|   +-- additions                several may have the role id
|   +-- prefix                   beside from, or in an addition; only for identifiers
+-- dataset
|   +-- view                     identifiers of an object type, main one first; prefix; row number; geometry
|   +-- going through            one identifier of every object type in one pass
+-- evidence
    +-- one occurrence for many objects; share of what is met
+-- manifest and service file    the first ones of this plug-in

Published
+-- schema and guide             prefix and further identifiers, with an example

Tests
+-- each criterion and edge case, both formats
+-- parks and trees through the engine; a marker in all data with the released engine
+-- size                         100,000 objects in a Java process with 256 MiB
```

## B) Data Model
Nothing is stored. New in the view of a dataset:
- **Object type:** its identifiers. The first is the main identifier: that of the model if it has a place in the data, otherwise the first addition. All others are further ones.
- **Value:** its prefix, and whether it is only the row number of a table.
- **Element:** whether it holds geometries, also if all of them are empty.

Results:
- **Completeness:** value, and in the details `objects` and `withIdentifier`.
- **Uniqueness:** value, and in the details `identifiers`, `unique`, `mainIdentifiers`, `uniqueMainIdentifiers`.

While uniqueness is measured, a short fingerprint of each identifier is in memory with the address of its object, never the text. Limit: 500,000 values in one pass; only GML objects that repeat their identifier can reach it. What comes after counts as not assessable.

## C) Technical Decisions
- **The reader of datasets adds the prefix** (AC-2, AC-9): every later check gets the full identifier and cannot forget it.
- **One pass for the main identifiers of all object types, one for each further one** (AC-6, AC-15): a GML file with many object types is not read once per type.
- **Fingerprints instead of texts** (AC-15): identifiers may be long, and the files come from strangers.
- **The numbers of completeness come from the view; the data is read again only if there are gaps to locate** (AC-4, AC-5).
- **The view says what is a row number** (AC-10), because checks know no formats. Only a key column with whole numbers is one.
- **Nothing to measure is `inapplicable`** (AC-11), as in the guide of `off-checks-inspire-tn`, with `NOTHING_TO_ASSESS`, the two or four counts and the evidence.
- **Shares have 12 decimals, cut off** (AC-4, AC-7), as in the completeness check of the engine.

## D) Dependencies
- No new packages.

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-6:** uniqueness over the whole dataset needs all main identifiers in memory at once · **not listed**, cheaper variant: unique within the object type only, which the spec rejects
- **AC-1:** each further identifier is one more pass over the data · **not listed**, cheaper variant: measure only the main identifier
- **AC-15:** time and memory · **not listed**, cheaper variant: a smaller volume

## H) Consequences
At the load from the spec (100,000 objects):
- **Memory:** within 256 MiB of heap, the limit of AC-15; the result is in [qa-report.md](qa-report.md)
- **Response time:** seconds, far below the limit of 90 s; each further identifier adds one reading of the data
- **Storage growth:** none
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** typed values, references, strict JSON (AC-4, AC-7, AC-13)
- **Candidate to move:** none. Reading and measuring spatial data belongs here by the placement rule

## Decision Log
- **Decision:** checks take identifiers only from the view, which knows the main one and has added the prefix | **Simpler alternative:** each check looks for the role and adds the prefix | **Why not enough:** the checks for two datasets and for references come later; one that forgets the prefix finds other identifiers (AC-1, AC-2) (2027-01-01) → record docs/decisions/PROJ-6-identifiers-with-prefix-from-the-view.md
- **Decision:** go through one identifier of every object type in one pass | **Simpler alternative:** the existing way, one object type at a time | **Why not enough:** a GML file would be read once per object type; with 30 types that alone could break AC-15 (2027-01-01)
- **Decision:** a small common base of the two checks inside `identifier` | **Simpler alternative:** two separate classes | **Why not enough:** AC-11 and AC-12 ask for the same answers; they would be written twice (2027-01-01)
- **Decision:** the share is calculated from the counts of the evidence | **Simpler alternative:** each check divides | **Why not enough:** value and evidence could contradict each other (AC-4, AC-7) (2027-01-01)
- **Decision:** a geometry that only the model names, without a place in the data, does not make a table count | **Simpler alternative:** the model decides | **Why not enough:** the description is never trusted; the data has no geometry then (AC-3) (2027-01-01)
- **Decision:** a key column with texts gives no hint | **Simpler alternative:** any key column | **Why not enough:** the sentence would be wrong for a worldwide identifier used as a key (AC-10) (2027-01-01)

## Implementation
Built as planned. Notes:
- An identifier whose value is neither text nor number, such as an image in a column, counts as having a value but is not assessable for uniqueness: it is in the denominator and not met.
- If an object repeats its identifier with several values, the number in its gap is that of the value that most objects share.
- Spaces at the start of a prefix are removed too, because values are compared with prefix and without spaces around them.
- An element inside an addition is an identifier of the object type only if it has an entry of its own, named by its path.
- Two entries of a description may name the same GML type with two prefixes. Until now the values of the first entry were not counted; now both are.
