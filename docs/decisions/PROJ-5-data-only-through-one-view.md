# Data only through one view, with one answer to an unreadable dataset

**Status:** in force
**Date:** 2027-01-01
**Source:** [PROJ-5](../../features/PROJ-5-reading-datasets/design.md), AC-3, AC-22 and AC-24

## Context
All checks read GeoPackage and GML. If each looked into the formats on its own, the same data would get different numbers, and every check would need its own protection against hostile files.

## Decision
- Only the building block `dataset` opens data files. Everything else calls `DataReader.read` and gets either the views of all datasets or the errors, never both.
- A check returns `InvalidData.result` when there are errors: no value, the limitation `DATASET_UNREADABLE` or `DESCRIPTION_INVALID`, and the errors in the evidence.
- The view has one meaning for both formats: with value, empty with a reason, empty. A format reader reports only what an object has at a place; counting is shared.
- Identifiers are not in the view. A check goes through them with `DatasetView.identifiers` and keeps no list of values in its evidence.

## Alternatives considered
- **Each check queries the formats it needs:** simpler for one check, but the numbers would soon differ.
- **Use the files that can be read:** a result over half of the input would mislead.

## Consequences
- A new format is a new reader inside `dataset`; no check changes.
- `dataset` depends on `evidence`, because the answer to an unreadable dataset contains evidence.
- Codes of the data are in the view, because checks compare them. A check must not write them into evidence, except as [PROJ-8](PROJ-8-evidence-shows-only-codes.md) allows.

## Check
`git grep -liE "sqlite|geopackage|XMLStream|opengis.net/gml" -- src/main/java` finds files only below `dataset/internal/`, apart from package descriptions. `ExampleViewTest` compares the views of both formats, and `DescriptionIT` shows the answer through the engine.
