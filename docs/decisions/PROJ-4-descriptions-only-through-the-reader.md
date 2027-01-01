# Dataset descriptions only through the reader, with one answer to an invalid one

**Status:** in force
**Date:** 2027-01-01
**Source:** [PROJ-4](../../features/PROJ-4-dataset-description/design.md), AC-18 to AC-21

## Context
Almost every check needs the dataset description. The checks are built one after the other. If each read the file on its own, one would accept what another refuses, and a typing error could look like a gap in the data.

## Decision
- Only the building block `description` reads `dataset-description.json` and model files. Everything else calls `DescriptionReader.read` and gets either the checked datasets or the errors, never both.
- A check returns `InvalidDescription.result` when there are errors: no value, the limitation `DESCRIPTION_INVALID`, and the errors in the evidence.
- What is only not filled in is no error. It is empty in the view, and the check decides what that means.
- An error has a code and a sentence from a fixed list. Several sentences may share a code.

## Alternatives considered
- **Each check reads the members it needs:** simpler at first, but the answers to the same mistake would soon differ.
- **A partly valid description is used as far as possible:** results would rest on guesses.

## Consequences
- `description` depends on `evidence`, because the answer to an invalid description contains evidence.
- A new member of the format is a change in the reader, its published schema and the guide for data providers, and needs a new version of the format once 0.1 is released.

## Check
`git grep -lE "dataset-description\.json|FILE_NAME = " -- src/main/java` finds files only below `description/internal/`, apart from the evidence file name in `EvidenceWriter.java` and package descriptions. `MistakesTest` has a case for every code, and `DescriptionIT` shows the answer through the engine.
