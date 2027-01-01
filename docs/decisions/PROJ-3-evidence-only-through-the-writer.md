# Evidence only through the writer, without values from the data

**Status:** replaced by [PROJ-8-evidence-shows-only-codes.md](PROJ-8-evidence-shows-only-codes.md)
**Date:** 2027-01-01
**Source:** [PROJ-3](../../features/PROJ-3-plugin-wiring/design.md), AC-25 and AC-32

## Context
Evidence leaves the operator's system with the report, while the data may be confidential. Several checks write evidence, built independently of each other. A rule that every check has to remember would be broken sooner or later.

## Decision
- Every check writes its evidence with `EvidenceWriter` in the building block `evidence`, and with nothing else.
- A check declares its findings in a fixed list: code, sentence, measured quantities with their unit.
- When it reports one, it passes only names (file, object type, property), numbers it has counted or measured, and technical addresses (`gml:id` or row number). There is no parameter for free text, and none may be added.

## Alternatives considered
- **Ready-made message texts from the check:** simpler, but a text can hold any value.
- **Remove values afterwards:** the writer cannot know what is a value and what is a name.

## Consequences
- A new kind of finding needs a new entry in the list of its check.
- An error in a dataset description is an address too: its place is a JSON Pointer, which may contain a code that the provider wrote there (PROJ-4, AC-19). This is the only exception.
- A check must not pass a value from the data as a name. The types cannot tell them apart, so the marker test has to cover every new check.

## Check
`CommandLineIT` puts a marker into every cell of a GeoPackage and looks for it in evidence, report and log. Each new check repeats this with its own data.
