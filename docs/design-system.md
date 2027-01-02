# Design System: Definitions, Evidence and Profiles

> Decided with `/init` on 2027-01-01. There is no graphical interface. The "design" is what people read: definitions, evidence, the dataset description, the profiles and the README. The guide of [`off-checks-inspire-tn`](https://github.com/open-fitness-framework/off-checks-inspire-tn/blob/main/docs/design-system.md) applies to definition documents, results, evidence format, plug-in manifest and Java surface. This document says what is different or added.

## Principles

1. **What is there, then what is missing.** Every result gives its counts ("9 of 10 crossings connected"). The evidence then lists only the gaps.
2. **Every gap has a place.** Property, object, crossing, position, distance: enough to go and look.
3. **Between, not at fault.** A gap at a crossing is described from both sides, in the same words for both. No text says that one dataset is wrong.
4. **Any data model.** No definition mentions INSPIRE, a theme, or a property name. Where INSPIRE matters, it is in the profile.
5. **Evidence, never verdicts.** Never "fit", "compliant", "valid", "official".
6. **No values from the data, except codes.** A code without explanation is shown itself, with its property, the number of objects and the place of one example, so that it is clear what to explain (PROJ-8). It has at most 50 characters. An error in a dataset description may also show a code that the provider wrote there (PROJ-4). Everything else stays out.

## Ids and versions

- Definitions: `https://open-fitness-framework.org/defs/<name>/<major>.<minor>`, starting with `0.1`. Proposed names, fixed in each feature's `/write-spec`: `identifier-completeness`, `identifier-uniqueness`, `spatial-reference-consistency`, `key-element-documentation`, `element-documentation`, `code-documentation`, `common-reference-system`, `combined-identifier-uniqueness`, `connected-crossings`, `comparable-crossing-classes`.
- Check ids: `https://open-fitness-framework.org/ofe/checks/<name>`.
- Profiles: `https://open-fitness-framework.org/profiles/<name>/<version>`, starting with `0.1`:

  | Profile | Id ends with |
  |---|---|
  | INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal) | `inspire-seamless-use-roads-proposal/0.1` |
  | INSPIRE Seamless Use – Cross-Border Roads (proposal), example Auria–Borea | `seamless-use-cross-border-roads-proposal/auria-borea/0.1` |
  | Cross-Border Overview Map of Roads (proposal), example Auria–Borea | `cross-border-overview-map-proposal/auria-borea/0.1` |

  A cross-border profile names its list of crossings, so every border needs its own: the part before the version says which one.

- The names must not clash with definitions of other OFF repositories; `attribute-completeness` of the OFE, for example, is something else.

## Results

- Shares are decimals from 0 to 1, truncated, with the two counts in `details` as integer strings, as in the OFE's `attribute-completeness`.
- **Key and all elements:** `key-element-documentation` has the share of key elements as its value and the counts of all elements in its details. So one report shows both. `element-documentation` has all elements as its value, for profiles that want to require it.
- **Nothing to measure** is not a full score: no codes in the data or no objects give a result without a value and say why: limitation `NOTHING_TO_ASSESS`, and counts of 0 in the details. The status is `inapplicable` in PROJ-7 and `inconclusive` in PROJ-8; each definition states its own.

## Evidence

- One JSON file, `evidence.json`, with these members in this order: `definition`, `parameters`, `counts` (`total`, `met`, `notAssessable`), `gaps`, `gapsOmitted`, `hints`, `hintsOmitted`, `truncated`. `total` is `met` plus `notAssessable` plus all gaps, also those not listed. So `total` counts gaps: in `comparable-crossing-classes` a crossing can have a gap on each side, and `total` can then be larger than the number of crossings. The value and the details of that check count crossings.
- Gaps and hints are grouped: `code` (`UPPER_SNAKE_CASE`), `message` (an English sentence), `count` and `occurrences`. An occurrence has a `place` (`folder`, `file`, `type`, `property`, `object`, at least one of them; for a crossing of a pinned list `crossing` with `id`, `longitude` and `latitude`; for an error in a dataset description `file` with `pointer`, a JSON Pointer, or with `line` and `column`) and, if something was measured, `measured` with name, value and unit. A code in use stands between them as `codeInUse`. A code of more than 50 characters is cut at its end, an address at its beginning, with `…` at the cut. Usually one occurrence is one gap. If one cause in one place concerns many, a single occurrence stands for all of them, and `count` has their number (PROJ-7).
- The check configuration sets `maxGroups` and `maxOccurrencesPerGroup` (1 to 10,000, default 100). They change what is listed, never the counts. In total at most 10,000 occurrences and 16 MiB; gaps come first.
- Each check has a fixed list of codes and sentences with places for names, numbers and addresses. The only value from the data that it can pass is a code in use, and only for an element of the kind `code`. Names longer than 256 characters are cut and end with `…`.
- An object is named by its technical address (`gml:id` or row number), never by its identifier from the data.
- At a crossing (PROJ-12): the id and the position of the crossing from the agreed list as its place; `sides`, in the order of the folders, each with the place of the road and, if it is not on the main network, `linksInPart`; the distance between the two road ends in metres with two decimals. For classes (PROJ-13), each gap has only the side that is the cause, and the hint `CLASS_DIFFERS` has both links, each with `sharedCode`, the code of the pinned model, cut like a code in use. No coordinate of the data ([record](decisions/PROJ-8-evidence-shows-only-codes.md)).
- **Hints** are separate from gaps and never change a result, for example a property declared as free text that looks like codes.

## Dataset description

- Models of object types use the open standard OGC Schemas (JSON Schema). The file `dataset-description.json` says where their elements are in the data and explains the rest. Both are defined in PROJ-4 and explained for providers in [dataset-description.md](dataset-description.md).
- Every member of our own file has a plain English name and an explanation in its published schema.
- Names of types and properties exactly as in the data. Explanations in any language, one per file, named in the file.
- Kinds of a property follow from the model: `identifier`, `geometry`, `relation`, `code`, `measurement`, `time`, `text` and `unnamed`. Key are the first five and `unnamed`.
- An explanation that only repeats the name does not count as documentation.

## Profiles

- Every requirement has a short title, one sentence in plain words, and its source: an article, a good practice, or "proposed by this project".
- The description of every profile says in its first two sentences: it is a proposal for a Directive that is not adopted yet, and FIT does not mean legal compliance.

## README

Written for data providers first: what the checks tell you, how to describe your data, how to get a result, how to read the gaps. Then installation, limits and trust for operators, and the definitions for profile authors. Commands are POSIX shell and tested.

## Words

| Write | Not |
|---|---|
| gap, remaining gap | error, defect, failure (of a dataset) |
| connected, not connected | correct, incorrect |
| the two road ends are 15 m apart | A is 15 m off |
| proposal, minimum | standard, official, compliant |
