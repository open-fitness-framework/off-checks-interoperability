# Features

> Central overview. `/init` created the feature map, `/write-spec` writes the specs, the factory maintains the status.

Next free ID: PROJ-23

| ID | Feature | Type | Status | Folder |
|----|---------|------|--------|--------|
| PROJ-1 | Conventions check | Platform | Planned | [PROJ-1-conventions-check](PROJ-1-conventions-check/) |
| PROJ-2 | CI (Maven, Java 21 and 25, Dependabot) | Platform | Planned | [PROJ-2-ci-test](PROJ-2-ci-test/) |
| PROJ-3 | Plug-in wiring: JAR, manifest and consistency tests, definition pins, evidence writer, test harness, proof of the engine's SQLite on the command line and in the check runner (taken over from `off-checks-inspire-tn`) | Product | Planned | [PROJ-3-plugin-wiring](PROJ-3-plugin-wiring/) |
| PROJ-4 | Dataset description: JSON format with schema, reader, limits, kinds of properties | Product | Roadmap | – |
| PROJ-5 | Reading datasets: objects, properties, mandatory properties, identifiers, reference system and line ends from GeoPackage (SQLite of the OFE) and GML 3.2 | Product | Roadmap | – |
| PROJ-6 | Identifier completeness and uniqueness | Product | Roadmap | – |
| PROJ-7 | Spatial reference: named in the description, the same in the data | Product | Roadmap | – |
| PROJ-8 | Documentation of key elements, all elements and codes | Product | Roadmap | – |
| PROJ-9 | Example data of both countries (version 1 and 2), the profile for one dataset, tests from data to decision, README for data providers | Product | Roadmap | – |
| PROJ-10 | Release as a check pack on GitHub Releases and Maven Central; **release 0.1** | Product | Roadmap | – |
| PROJ-11 | Two datasets in one assessment: reading both, common reference system (ETRS89 in degrees, UTM 31 to 33), no clashing identifiers | Product | Roadmap | – |
| PROJ-12 | Connected crossings: pinned list of crossings, tolerance, connection to the rest of each network | Product | Roadmap | – |
| PROJ-13 | Comparable road classes at crossings | Product | Roadmap | – |
| PROJ-14 | Cross-border profiles and tests from data to decision; **release 0.2** | Product | Roadmap | – |
| PROJ-15 | Publishing definitions and profiles to the public catalogue with each release | Product | Roadmap | – |
| PROJ-16 | Readable schema, links to registers, more reference systems | Product | Roadmap | – |
| PROJ-17 | Public page with the reasoning behind every requirement, and a way to comment | Product | Roadmap | – |
| PROJ-18 | Large datasets: 1 million objects within the default limits | Product | Roadmap | – |
| PROJ-19 | Routes across the border | Product | Roadmap | – |
| PROJ-20 | Comparison of two versions: was interoperability lost? | Product | Roadmap | – |
| PROJ-21 | More formats: GeoJSON, GeoParquet; existing descriptions such as GeoDCAT-AP | Product | Roadmap | – |
| PROJ-22 | Access: find, download, view (needs a concept, checks have no network) | Product | Roadmap | – |

**Build order:**
```
P0, release 0.1 (8 January 2027):  PROJ-1 → PROJ-2 → PROJ-3 → PROJ-4 → PROJ-5 → PROJ-6 ∥ PROJ-7 ∥ PROJ-8 → PROJ-9 → PROJ-10
P0, release 0.2 (11 January 2027): PROJ-11 → PROJ-12 ∥ PROJ-13 → PROJ-14
P1: PROJ-15 · PROJ-16 · PROJ-17 · PROJ-18
P2: PROJ-19 · PROJ-20 · PROJ-21 · PROJ-22
Product features start as soon as PROJ-2 is done. "∥" means independent; features still go to the factory one at a time.
```

Dependencies in detail (provisional until each spec is written; the spec's own Dependencies section decides): PROJ-3 ← 2 · PROJ-4 ← 3 · PROJ-5 ← 3, 4 · PROJ-6, 7, 8 ← 5 · PROJ-9 ← 6, 7, 8 · PROJ-10 ← 9 and the `release` environment with its secrets · PROJ-11 ← 5, 6 · PROJ-12 ← 11 · PROJ-13 ← 11 and the terms of the INSPIRE code list · PROJ-14 ← 12, 13, 10 · PROJ-15 ← 10 and a public catalogue

**If time runs short:** PROJ-13 goes first, then the transformation in PROJ-11 (both examples then use the same reference system). PROJ-12 stays, it is the core of release 0.2.

Questions left to each feature's `/write-spec`:
- PROJ-4: how the description is found in a snapshot (fixed file name or a role); languages of explanations.
- PROJ-5: how "mandatory" is recognised in GML without reading its schema (proposal for 0.1: the property has a value in every object); which GeoPackage geometry types are read.
- PROJ-8: when a free-text property looks like codes (proposal: few distinct values that repeat; only a hint).
- PROJ-9: names of the two invented countries; size of the networks.
- PROJ-12: road ends near a crossing that belong to another road; crossings with several roads.
- PROJ-13: which shared road classes, and the terms of the code list they come from.

**Status:** Roadmap (no spec yet) → Planned (spec written) → Done (merged; the factory sets it on the default branch). The progress in between is shown on the board.
