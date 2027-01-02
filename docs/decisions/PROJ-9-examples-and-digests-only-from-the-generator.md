# Example data, index and digests come only from the generator

**Status:** in force
**Date:** 2027-01-01
**Source:** [PROJ-9](../../features/PROJ-9-example-countries/design.md), AC-1, AC-12 and EC-4

## Context
The example datasets contain copies of the core models, and the profile names definitions and core models with their digests. If one of these files changes before a release, several others have to change with it. By hand, one is easily forgotten, and nobody can say later how a data file was made.

## Decision
- The four datasets and the map in `artifacts/examples/roads`, the index `artifacts/artifacts.json` and every digest in a profile are written by `scripts/generate-road-examples`, never by hand.
- The generator uses only files of this repository. It gives the same bytes on every computer: coordinates with `StrictMath`, GeoPackage with the SQLite library of the engine, no clock, random numbers with a fixed start.
- The ten agreed crossings and the border are fixed points in the generator (`Border`). They do not follow the sources.
- A new profile, core model or list of crossings gets its digest and its entry in the index here too.
- The orders for both countries in `artifacts/examples/roads/orders` come from the generator too (added with [PROJ-14](../../features/PROJ-14-cross-border-profiles/design.md)). They take the version in their addresses from `README.md`; `scripts/release/prepare` changes both in one step.
- The text of a profile is written by hand; the generator changes only its digests.

## Alternatives considered
- **Files by hand, with a test that only checks the digests:** less code, but the data could not be made again.
- **A script in another language:** another SQLite library writes other bytes.
- **Making the files during the build, without committing them:** they need fixed addresses in the tagged repository.

## Consequences
- After a change of a core model, definition or the generator: run the script and commit the result.
- A new version of sqlite-jdbc can change the bytes of the GeoPackage. Once the examples are released, their files must not change (`CLAUDE.md`); then the generator has to keep the published version as it is.
- PROJ-11 takes the crossings from `Border`.

## Check
`RoadExamplesTest` compares every generated file with the one in the repository, byte for byte. `git grep -n "Math\.\(sin\|cos\|tan\|sqrt\|atan2\|hypot\)" -- src/test/java/org/openfitnessframework/off/checks/interoperability/example | grep -v StrictMath` finds nothing.
