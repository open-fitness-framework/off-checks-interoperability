# Evidence only through the writer, and no value from the data but codes

**Status:** in force
**Date:** 2027-01-01
**Source:** [PROJ-8](../../features/PROJ-8-documentation/design.md), AC-12 and AC-14

## Context
Evidence leaves the operator's system with the report, while the data may be confidential. The record [PROJ-3](PROJ-3-evidence-only-through-the-writer.md) therefore allowed no value from the data at all. But a provider who has to explain a code must know which one, and people who read the evidence may not have the data. Codes are short values of a category and say nothing about a single object. This record replaces that one and keeps its rule for everything else.

## Decision
- Every check writes its evidence with `EvidenceWriter` in the building block `evidence`, and with nothing else.
- A check declares its findings in a fixed list: code, sentence, measured quantities with their unit.
- When it reports one, it passes only names (file, object type, property), numbers it has counted or measured, and technical addresses (`gml:id` or row number). There is no parameter for free text, and none may be added.
- **Exception:** a code in use may be shown, as a `ShownCode`. It can only be made for an element of the kind `code` and has at most 50 characters. A longer one is cut at its end, an address at its beginning, with `…` at the cut.
- It stands in the evidence as `codeInUse`, never in a sentence, a limitation, the details of a result or a log.
- **Not from the data, and therefore allowed** (added with [PROJ-12](../../features/PROJ-12-connected-crossings/spec.md)): the id and the position of a crossing from the pinned list, which is public. They are passed as a `ListedPoint`, which only takes an id in the form of the format `crossings/0.1`. Titles of crossings are free text and stay out. A coordinate of the data stays out as before.

- **Also not from the data** (added with [PROJ-13](../../features/PROJ-13-comparable-classes/design.md)): a code that the pinned model lists, as the `sharedCode` of a side. It is a `ShownCode` too and is cut in the same way.
- Whether an element is of the kind `code` is said by the pinned model if a check has one for it, otherwise by the description.

## Alternatives considered
- **Name only the place of the code:** no exception needed, but people would have to look into the data to know what to explain.
- **Pass the code as a name:** simpler, but then nothing would stop a check from passing any other value, with up to 256 characters.
- **Ready-made message texts from the check:** a text can hold any value.
- **Remove values afterwards:** the writer cannot know what is a value and what is a name.

## Consequences
- A new kind of finding needs a new entry in the list of its check.
- An error in a dataset description is an address too: its place is a JSON Pointer, which may contain a code that the provider wrote there (PROJ-4, AC-19).
- If a provider declares a column with confidential values as a list of codes, its values can appear in the evidence, cut to 50 characters. The guide for data providers says so.
- A check must not pass a value from the data as a name, nor as the code of another element. The types cannot tell them apart, so the marker test has to cover every new check.
- The codes in the view of `dataset` ([PROJ-5](PROJ-5-data-only-through-one-view.md)) may now be written into evidence, in this way only.

## Check
`git grep -n "ShownCode.of" -- src/main/java` finds only calls that pass a code of `ValueView.codes()` with the element of the same view, and in `SharedCodes` a `LineCode` or a listed code with the property of the pinned model. `git grep -n "new ListedPoint" -- src/main/java` finds only `CrossingList`. `CommandLineIT` and `DocumentationCommandLineIT` put a marker into every cell and look for it in evidence, report and log; only the marker of a code column may appear, and only in the evidence. Each new check repeats this with its own data.
