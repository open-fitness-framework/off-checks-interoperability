# Features

> Central overview. `/init` created the feature map, `/write-spec` writes the specs, the factory maintains the status.

Next free ID: PROJ-24

| ID | Feature | Type | Status | Folder |
|----|---------|------|--------|--------|
| PROJ-1 | Conventions check | Platform | Done | [PROJ-1-conventions-check](PROJ-1-conventions-check/) |
| PROJ-2 | CI (Maven, Java 21 and 25, Dependabot) | Platform | Done | [PROJ-2-ci-test](PROJ-2-ci-test/) |
| PROJ-3 | Plug-in wiring: JAR, manifest and consistency tests, definition pins, evidence writer, test harness, proof of the engine's SQLite on the command line and in the check runner (taken over from `off-checks-inspire-tn`) | Platform | Planned | [PROJ-3-plugin-wiring](PROJ-3-plugin-wiring/) |
| PROJ-4 | Dataset description: models in OGC Schemas (JSON Schema), one small file that says where their elements are in the data, reader, error messages, limits | Product | Planned | [PROJ-4-dataset-description](PROJ-4-dataset-description/) |
| PROJ-5 | Reading datasets: one view of object types, elements, values, codes and reference systems from GeoPackage (SQLite of the OFE) and GML 3.2, up to 100,000 objects | Product | Planned | [PROJ-5-reading-datasets](PROJ-5-reading-datasets/) |
| PROJ-6 | Identifier completeness and uniqueness | Product | Roadmap | – |
| PROJ-7 | Spatial reference: named in the description, the same in the data | Product | Roadmap | – |
| PROJ-8 | Documentation of key elements, all elements and codes | Product | Roadmap | – |
| PROJ-9 | Example data of both countries (version 1 and 2), the profile for one dataset, tests from data to decision, README for data providers | Product | Roadmap | – |
| PROJ-10 | Release as a check pack on GitHub Releases and Maven Central; **release 0.1** | Product | Roadmap | – |
| PROJ-11 | Two datasets in one assessment: reading both, start and end of lines, common reference system (ETRS89 in degrees, UTM 31 to 33), no clashing identifiers | Product | Roadmap | – |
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
| PROJ-23 | Road core model derived from the INSPIRE specification for transport networks, description of the INSPIRE road model, and a check that the mandatory elements of a core model are present | Product | Roadmap | – |

**Build order:**
```
P0, release 0.1 (8 January 2027):  PROJ-1 → PROJ-2 → PROJ-3 → PROJ-4 → PROJ-5 → PROJ-6 ∥ PROJ-7 ∥ PROJ-8 ∥ PROJ-23 → PROJ-9 → PROJ-10
P0, release 0.2 (11 January 2027): PROJ-11 → PROJ-12 ∥ PROJ-13 → PROJ-14
P1: PROJ-15 · PROJ-16 · PROJ-17 · PROJ-18
P2: PROJ-19 · PROJ-20 · PROJ-21 · PROJ-22
Product features start as soon as PROJ-2 is done. "∥" means independent; features still go to the factory one at a time.
```

Dependencies in detail (provisional until each spec is written; the spec's own Dependencies section decides): PROJ-3 ← 2 · PROJ-4 ← 3 · PROJ-5 ← 3, 4 · PROJ-6, 7, 8, 23 ← 5 · PROJ-9 ← 6, 7, 8, 23 · PROJ-10 ← 9 and the `release` environment with its secrets · PROJ-11 ← 5, 6 · PROJ-12 ← 11 · PROJ-13 ← 11, 23 · PROJ-14 ← 12, 13, 10 · PROJ-15 ← 10 and a public catalogue

**If time runs short:** PROJ-13 goes first, then the transformation in PROJ-11 (both examples then use the same reference system). PROJ-12 stays, it is the core of release 0.2.

Questions left to each feature's `/write-spec`:
- PROJ-8: when a free-text property looks like codes (proposal: few distinct values that repeat; only a hint). How elements outside a core model are recognised as mandatory (proposal: they have a value in every object, or the column forbids `NULL`). Whether evidence may show undocumented codes of the data.
- PROJ-9: names of the two invented countries; size of the networks.
- PROJ-12: road ends near a crossing that belong to another road; crossings with several roads.
- PROJ-13: how far classes may differ at a crossing (proposal: not at all).
- PROJ-23: which elements are in the core and which are mandatory (proposal: identifier, geometry, start and end node of a link, road class; identifier and geometry of a node); whether the core is named by the profile, so that providers cannot make it smaller (proposal: yes). The codes of the road class are the addresses of the INSPIRE registry entries; titles and explanations are copied from a pinned export by a script, and a test compares them.

**Status:** Roadmap (no spec yet) → Planned (spec written) → Done (merged; the factory sets it on the default branch). The progress in between is shown on the board.
