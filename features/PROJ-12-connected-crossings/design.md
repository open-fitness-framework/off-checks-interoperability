# Design: PROJ-12 Connected Crossings

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: new block `crossing` (was planned), `dataset` also gives lines with the names their references point to, `evidence` also shows a crossing of a pinned list and the two sides of a gap; Data and state: the list of crossings (was planned); Interfaces: new check with its definition, format `crossings/0.1` with its schema, list of Auria and Borea (was planned); Cross-cutting: answers to an unusable list and to other than two networks; records: new `docs/decisions/PROJ-12-one-way-to-find-ends-at-a-crossing.md`, `docs/decisions/PROJ-8-evidence-shows-only-codes.md` extended as the spec demands, `docs/decisions/PROJ-10-recorded-documents-never-change.md` now names lists of crossings

## A) Components
```
Plug-in (main code)
+-- crossing                     new check "connected-crossings"
|   +-- parameters               list, model of the links, tolerance, search radius
|   +-- list of crossings        reads and checks the pinned GeoJSON file
|   +-- roles of the model       geometry and the two references to nodes
|   +-- network                  one pass over the links: parts, main network, ends near crossings
|   +-- comparison               nearest pair of ends for each crossing, one gap or none
+-- dataset
|   +-- lines                    for each object: its ends and the names its references point to
+-- evidence                     a crossing as a place, the sides of a gap, a folder as a place

Plug-in (resources)
+-- definition 0.1, plug-in manifest, list of checks

Published files
+-- schema of the format "crossings/0.1"
+-- list of the ten crossings of Auria and Borea, index entry

Tests
+-- generator: writes the list from Border and its entry in the index
+-- rules, edge cases, both formats; Auria and Borea and their variants
+-- released engine: a marker and coordinates of the data never get out
+-- size: two networks with 100,000 links each, 1,000 crossings, 256 MiB
```

## B) Data Model
**A list of crossings** is a public GeoJSON file with format, address and title. Each crossing has an id of up to 50 characters, a position, and possibly a title. At most 1,000 crossings and 1 MiB.

**While the check runs**, it keeps for each network:
- for each link, to which connected part it belongs
- the ends near a crossing, each with the address of its link
- how many links have no usable ends, and which reference systems are not supported

**Result:** value, and in the details `connectedCrossings` and `crossings`.

**A gap** has as its place the id and the position of the crossing from the list. Its sides say for each network concerned: folder, file, object type and address of the link, and for `NOT_ON_MAIN_NETWORK` the number of links of its part. `TOO_FAR_APART` has the distance.

Nothing is stored.

## C) Technical Decisions
- **The view hands over line ends and node names together, object by object** (AC-5, AC-7): only `dataset` knows formats, coordinates and forms of references. The check says which elements it needs by their path in the pinned model and never sees a name of the data model.
- **A reference into another file has a name too** (AC-7): it is the text after the last `#`, as for a full address. For linked values (PROJ-23) such a reference still finds nothing, because there the object itself is needed.
- **Each network is read once, one after the other** (AC-19): parts are joined while reading, and only ends near a crossing are kept.
- **Distances are compared in whole millimetres** (AC-8, AC-9, EC-3): that is the precision of the positions. Without it, rounding in the last digit would decide whether 5 m are "at most 5 m".
- **The distance is shown with two decimals, rounded; one just above the tolerance is rounded up** (AC-11): a gap never shows a distance that looks like the tolerance.
- **Of a link with both ends at the same crossing only the nearer counts** (EC-2), even if the other one is closer to the road of the other country.
- **Equal pairs are decided without looking at the order of the folders** (AC-12, AC-16): first the distance, then how near both are to the crossing, then the addresses.
- **Order of the answers:** configuration, parameters, list, model, data, number of networks, reference systems. Only the first problem is reported (AC-3 to AC-6, AC-14).
- **Links outside the area of ETRS89, with exchanged axes or unreadable positions** count as links without usable ends (AC-13). `common-reference-system` names them.

## D) Dependencies
- No new packages

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none. New limits for a list: 1 MiB, 1,000 crossings (AC-3)

## G) Cost drivers
- **AC-19, two networks with 100,000 links each:** one pass for each network, node names as short fingerprints, a cheap comparison before every exact distance · listed in the spec
- **AC-7, main network instead of any road:** the connected parts of the whole network are needed, not only the links at the border · **not listed**, cheaper variant: distance only (rejected in the spec)
- **AC-3, evidence says what is wrong and where in a list:** a reader with its own sentences and places · **not listed**, cheaper variant: only "the list is not usable", as for models

## H) Consequences
At the load from the spec (two networks with 100,000 links each, 1,000 crossings):
- **Memory:** within 256 MiB of heap (AC-19)
- **Response time:** far below the limit of 120 s; measured in [qa-report.md](qa-report.md)
- **Storage growth:** none; the evidence is at most 16 MiB per run
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** strict JSON with limits (AC-1, AC-3), references to pinned files (AC-4), typed values (AC-10)
- **Candidate to move:** none. Reading and measuring spatial data belongs here by the placement rule

## Decision Log
- **Decision:** list, search radius, main network and ends at a crossing are found in one place in `crossing` | **Simpler alternative:** everything inside the one check | **Why not enough:** the check of road classes (PROJ-13) looks at the same ends; if it found them in another way, both would speak about different roads at the same crossing (AC-8, AC-9) (2027-01-02) → record docs/decisions/PROJ-12-one-way-to-find-ends-at-a-crossing.md
- **Decision:** the crossing in the evidence is a type of its own that only takes an id in the form of the format and a position | **Simpler alternative:** pass the id as a name and the position as numbers | **Why not enough:** then nothing would stop a check from passing a coordinate of the data the same way (AC-12, record of PROJ-8) (2027-01-02)
- **Decision:** a list of sides for each gap | **Simpler alternative:** the folders in the sentence | **Why not enough:** a gap needs the address of a link for each side (AC-11), and each crossing would be a group of its own (2027-01-02)
- **Decision:** the list is read in `crossing` | **Simpler alternative:** the reader for descriptions in `description` | **Why not enough:** that reader is for descriptions and models, and its errors have other codes (AC-3) (2027-01-02)
- **Decision:** a network finds its parts while it is read, without a graph library | **Simpler alternative:** none needed; joining sets is a few lines (AC-7) (2027-01-02)

## Implementation
Built as designed. In detail:
- At crossing 4 of version 1 the ends are just under 14.995 m apart, which the evidence shows as 14.99 m (AC-15).
- Two limitations can apply at once, for example an unusable list and an unreadable dataset. Only the first is reported, in the order of section C.
- If not exactly two datasets have links, the hint `NETWORKS_FOUND` says how many have.
- Links whose reference system is not stated or not recognised also give `REFERENCE_SYSTEM_NOT_SUPPORTED`; their position is not known.
- Only properties at the top of the model of the links are looked at.
- A point of the list has exactly two numbers. A height is refused, because it would be ignored without a word.
- The release scripts now also record lists of crossings and name them in the release notes, as the record of PROJ-10 asks for a new kind of document.
