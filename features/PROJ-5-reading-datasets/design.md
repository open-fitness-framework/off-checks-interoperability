# Design: PROJ-5 Reading Datasets: GeoPackage and GML

**Spec:** [spec.md](spec.md)

**Architecture impact:** Building blocks: `dataset` is built and may now depend on `evidence`; Data and state: data files are read by `dataset`; Interfaces: `sqlite-jdbc` is used by `dataset`; Cross-cutting: an unreadable dataset gives the same result in every check; Known debt: sqlite-jdbc is now used by main code; records: new `docs/decisions/PROJ-5-data-only-through-one-view.md`

## A) Components
```
Plug-in (main code)
+-- dataset
|   +-- entry                    description first, then the data; views or errors, never both
|   +-- view                     dataset > object type > elements of the data, described values, hints
|   +-- binding                  each name or path of the description is tied to an element of the data
|   +-- counting                 the same code for both formats: values, codes, composed, linked
|   +-- GeoPackage               read-only SQLite, tables, columns, header of a geometry
|   +-- GML                      guarded XML stream, members, properties, nested paths, geometries
|   +-- errors and hints         fixed lists of codes and sentences
+-- description
    +-- shared result            now also for an unreadable dataset

Published
+-- example of parks and trees   key column and gml:id explained in both descriptions
+-- guide for data providers     paths, new error codes, hints

Tests
+-- parks and trees              equal views from both formats, on every run
+-- one case per error and hint, limits, safety, encodings
+-- size                         100,000 objects in a Java process with 256 MiB
+-- sample check                 a measurement through the engine
```

## B) Data Model
Nothing is stored. A dataset in the view has:
- **Object types:** the description of each, its number of objects, its elements and its described values.
- **Element** (a column, a direct property, or a nested element that the description names): name as in the data, the element that contains it, whether it was found, what explains it, three numbers, geometry types, reference systems, names of other nested elements.
- **Described value** (a property of the model with a place, or an addition): three numbers, and for codes each code with its number of objects, first object and code of the model. Composed and linked values exist only here, because they are no single element of the data.
- **Hints:** code, place, number of objects.

The values of an identifier are not in the view. A check walks through them, and the data is read again for it.

## C) Technical Decisions
- **Both formats only report what an object has at each place; everything else is counted once** (AC-13 to AC-18, AC-22): so the same data gives the same numbers.
- **Linked values need a first pass** (AC-18): the linked objects can stand after the objects they belong to. The first pass keeps a short fingerprint of each key and value, not the text.
- **Elements and described values are two lists** (AC-8, AC-16 to AC-18): a linked condition belongs to the tree, but its column to the inspection.
- **The GML reader of `off-checks-inspire-tn` is taken over in parts** (AC-25 to AC-27): encoding, guarded stream, limits and parser settings with their tests. Its index of road objects is not.
- **SQLite decides in the query what is empty** (AC-14, AC-25): only texts that are needed and the first bytes of a geometry reach the plug-in.
- **SQLite asks regularly whether it was interrupted** (AC-31): long queries stop too.
- **An error about a name points into the description, an error about a file to the file** (AC-24): this also decides the limitation.

## D) Dependencies
- No new packages. `sqlite-jdbc` is already provided by the OFE (needed by AC-4).

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-29, AC-30:** 100,000 objects in 256 MiB; streams, fingerprints, and a second pass for links · listed in the spec
- **AC-18:** linked values · listed in the spec
- **AC-25 to AC-28:** safe reading · listed in the spec
- **AC-10:** nested elements, with names of all others · **not listed**, cheaper variant: only direct properties in version 0.1
- **AC-19:** identifiers without the list in memory, also linked ones · **not listed**, cheaper variant: keep up to 100,000 identifiers in memory

## H) Consequences
At the load from the spec (100,000 objects with 10 elements):
- **Memory:** within 256 MiB of heap, the limit of AC-29; the result is in [qa-report.md](qa-report.md)
- **Response time:** seconds, far below the limit of 60 s; each check reads the data itself, and a check of identifiers reads it again
- **Storage growth:** none
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package, and its use in `description`)
- **Reused:** escaping of JSON Pointers (AC-24)
- **Candidate to move:** none. Reading spatial data belongs here by the placement rule

## Decision Log
- **Decision:** checks get data only from the view of `dataset` and answer an unreadable dataset with its shared result | **Simpler alternative:** each check queries the formats | **Why not enough:** AC-22 and AC-24 ask for the same numbers and the same answer in all checks (2027-01-01) → record docs/decisions/PROJ-5-data-only-through-one-view.md
- **Decision:** `dataset` may depend on `evidence` | **Simpler alternative:** errors and hints as plain texts | **Why not enough:** the fixed lists of sentences keep values out (AC-28), and every check would translate them (2027-01-01)
- **Decision:** one failed dataset leaves no dataset for the check | **Simpler alternative:** offer the others | **Why not enough:** the same rule as for descriptions; a result over half of the input would mislead (AC-24) (2027-01-01)
- **Decision:** read GML twice if there are linked values | **Simpler alternative:** one pass that keeps all objects | **Why not enough:** memory (AC-29) (2027-01-01)
- **Decision:** limits of our own where AC-27 has none: 1,000 other nested names per object type, 1,000 undescribed object types per GML file, 1,000,000 links, 16 MiB of needed text per object; codes above 1,000 characters are shortened in the view but told apart | **Simpler alternative:** no limit | **Why not enough:** a hostile file could fill the memory (AC-25 to AC-27) (2027-01-01)
- **Decision:** text of only spaces is empty in both formats | **Simpler alternative:** only the empty text in a column | **Why not enough:** the same data would give other numbers in GML (AC-14, AC-22) (2027-01-01)

## Implementation
Built as planned. Notes:
- A `nilReason` on a GML property also explains why the nested elements in it are empty.
- After `TOO_MANY_OBJECTS`, the remaining files are not read, so their errors are not listed.
- A table that `gpkg_contents` does not list gives `SOURCE_NOT_FOUND`; a virtual table gives `SOURCE_IS_VIEW`.
- A GML path that no object has is an element with the number 0 and a hint, not an error.
- A GML link finds objects only in its own file. A column of a GeoPackage finds key columns, also in another GeoPackage, but never a `gml:id`.
- Keys stored as numbers are compared by value (`1.0` finds `1`), keys stored as texts exactly.
