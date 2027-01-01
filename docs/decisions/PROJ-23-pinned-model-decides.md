# The pinned model says what is mandatory, not the copy next to the data

**Status:** in force
**Date:** 2027-01-01
**Source:** [PROJ-23](../../features/PROJ-23-road-core-model/design.md), AC-11 and AC-12

## Context
A data provider puts a copy of a model next to the data and names it in the dataset description. A check that measures against a model could read this copy. But the provider can change it, by mistake or to get a better result, and the same result would then mean something different for every dataset.

## Decision
- A check that measures against a model gets it through its parameters: the `$id` and the SHA-256 of the file. The engine hands it over as a pinned artifact.
- What the model demands (mandatory properties, later perhaps types or codes) is read from this file only. It is read with `PinnedModel` in the building block `description`, by the same rules as a file next to the data.
- An object type belongs to the model if the model that its description names has the same `$id`.
- The description only says where things are. If the copy of the provider has other content, the evidence has the hint `MODEL_DIFFERS`; the value does not change. Content is compared as JSON, so line ends, spaces and the order of members do not matter.
- A pinned file that is missing, not valid or has another `$id` gives no value and `MODEL_UNUSABLE`.

## Alternatives considered
- **Use the model that the description names:** no parameter needed, but a provider could pass with a smaller model.
- **Refuse a copy that differs:** strict, but a result is still possible and more useful than none.
- **Compare the SHA-256 of the copy:** simpler, but an editor that changes line ends would cause a hint that nobody understands.

## Consequences
- A profile names its models with their digest. A new version of a model needs a new version of the profile.
- A published model file never changes; a change is a new version with a new `$id`.
- A property that the provider took out of the copy still counts, as one without a place in the data.
- Documentation checks ([PROJ-8](../../features/PROJ-8-documentation/design.md)) still use the copy, because they measure what the provider explains.

## Check
`git grep -n "\.required()\|mandatory()" -- src/main/java` finds uses only in `description` and, in `completeness`, on models of `NamedModels`. `MandatoryShareTest` changes the copy of the provider and expects the same number of mandatory values.
