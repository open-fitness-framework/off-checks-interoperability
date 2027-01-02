# PROJ-10: Recorded documents never change, and only the preparation of a release records them

**Status:** in force
**Date:** 2027-01-02
**Source:** [features/PROJ-10-release/design.md](../../features/PROJ-10-release/design.md), Decision Log

## Context
Reports name definitions, profiles and core models by id and digest. A catalogue refuses other bytes under the same id and version. Before a release these documents may still change; afterwards a change would take the meaning from old reports. The digests pinned in the tests do not help, because they are changed together with the document.

## Decision
- `scripts/release/prepare` records every definition, profile, core model and the schema of the dataset description in `src/build/recorded-documents.json`, with id, version, digest and release. Nobody adds entries by hand.
- The build fails if a recorded document has other bytes under its id and version. A change is a new version with a new id.
- A document may go only if `CHANGELOG.md` names its id under "Removed".
- Entries may be taken back only by a pull request, and only while their version has not been released.

## Alternatives considered
- **Only the digests pinned in the tests:** nothing says which of them are released.
- **Comparing with the files of the last release on GitHub:** the build would need the network.

## Consequences
- A new kind of published document, for example the list of crossings (PROJ-11, PROJ-12), needs its folder in both lists: `freezable()` in `scripts/release/pack.py` and `FOLDERS` in `RecordedDocuments`.
- The generator of the examples writes digests into the profile. After a release, a changed core model therefore needs a new version of the profile as well.

## Check
`RecordedDocumentsTest` compares the repository with the record. `git log --format=%s -- src/build/recorded-documents.json` shows only preparations of releases, corrections before a release, and the commit that created the file.
