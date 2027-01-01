# Identifiers only from the view, main one first and with their prefix

**Status:** in force
**Date:** 2027-01-01
**Source:** [PROJ-6](../../features/PROJ-6-identifiers/design.md), AC-1, AC-2 and AC-9

## Context
An object type may have several identifiers, and the description may put a prefix before each. Later checks compare identifiers of two datasets or follow references to them. If one of them chose another main identifier or forgot the prefix, it would find other objects than the rest.

## Decision
- The main identifier of an object type is the first of `ObjectTypeView.identifiers()`: that of the model if it has a place in the data, otherwise the first addition with the role `id`. All others are further identifiers.
- `DatasetView.identifiers` hands over values with their prefix and without spaces around them. No check adds a prefix or looks for the role itself.
- A check that has to remember identifiers keeps their `Fingerprint`, not the text.

## Alternatives considered
- **Each check reads role and prefix from the description:** simpler for one check, but the rule would be written several times.
- **Apply the prefix in every value of the view:** only identifiers have one, and codes must stay as they are in the data.

## Consequences
- `DatasetView.identifiers` goes through the data once for the n-th identifier of every object type. Each further identifier costs one more pass.
- A reference in the data that holds the value without prefix has to be compared through the view as well; the feature that does so decides how.

## Check
`git grep -nE "prefix\(\)|Kind\.IDENTIFIER" -- src/main/java` finds files only below `description/internal/` and `dataset/internal/`, apart from `ElementShares` in `documentation`, which only needs to know that an identifier has no unit (PROJ-8).
