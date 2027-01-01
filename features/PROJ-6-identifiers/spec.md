# PROJ-6: Identifier Completeness and Uniqueness

**Status:** Planned
**Created:** 2027-01-01

Two measurements: how many objects have an identifier, and how many identifiers are unambiguous.

## Dependencies
- PROJ-3 (Plug-in wiring): evidence, harness, definition pins
- PROJ-4 (Dataset description): the property with the role `id`, composed values. This feature adds the member `prefix` to the format and allows several additions with the role `id` (AC-1, AC-2).
- PROJ-5 (Reading datasets): all values of an identifier with the address of each object

## User Stories
- As someone who combines data, I want to know that every object can be named without doubt, so that references between datasets hold.
- As a data provider whose database numbers each table from 1, I want to make my identifiers unambiguous with one line in the description, so that I do not have to change my data.
- As a data provider, I want to see which objects share an identifier, so that I can find the cause.

## Out of Scope
- Whether identifiers stay the same between two versions of a dataset (PROJ-20)
- Identifiers of two datasets together (PROJ-11)
- References that point to an identifier, and whether they have a target
- Rules for the form of an identifier, for example that it is an address
- Showing identifiers in the evidence

## Acceptance Criteria

**What counts as an identifier**
- [ ] AC-1: Given a described object type, then its **main identifier** is the property with the role `id`: that of the model if it is used in `properties`, otherwise the first addition with this role in the order of the file. **Further identifiers** are all other additions with the role `id`. So several additions of an object type may have this role, with or without a model. This feature changes the reader of PROJ-4 accordingly, which refuses a second one with `MODEL_INVALID`. In a model file the rule of OGC Schemas stays: at most one (PROJ-4 AC-14). The type of every identifier is still a string or an integer.
- [ ] AC-2: Given an identifier in the description, then it may have a `prefix` (text of 1 to 200 characters): next to `from` in `properties`, or as a member of the addition. The value of the identifier is then the prefix followed by the value from the data. `prefix` on a property without the role `id` gives `PREFIX_NOT_ALLOWED`. The published JSON Schema and the guide for data providers explain both, `prefix` and further identifiers, with an example.

**Completeness** (`identifier-completeness`, version 0.1)
- [ ] AC-3: Given a dataset, then the objects that count are those of every described object type that has a geometry or an identifier. Tables with neither do not count.
- [ ] AC-4: Given these objects, when the check runs, then its value is the number of objects whose main identifier has a value, divided by their number, and `details` has both numbers.
- [ ] AC-5: Given an object without a main identifier, then it is a gap: `IDENTIFIER_NOT_DESCRIBED` (the object type has none in the description), `IDENTIFIER_EMPTY` or `IDENTIFIER_EMPTY_WITH_REASON`, each with object type, property and the address of the object. A type without identifier is one occurrence with its number of objects, not one per object.

**Uniqueness** (`identifier-uniqueness`, version 0.1)
- [ ] AC-6: Given the main identifiers of all object types, then each must occur once in the whole dataset. Given a further identifier, then each of its values must occur once within its object type.
- [ ] AC-7: Given all identifiers that have a value, when the check runs, then its value is the number of those that meet AC-6, divided by their number, and `details` has both numbers, and the same two numbers for the main identifiers alone.
- [ ] AC-8: Given objects that share an identifier, then all of them are gaps, `NOT_UNIQUE_IN_DATASET` or `NOT_UNIQUE_IN_TYPE`, with object type, property, address, and the number of objects that share it. The identifier itself does not appear.
- [ ] AC-9: Given two values, then they are compared exactly, with prefix, after removing spaces around them: `A1` and `a1` are different.
- [ ] AC-10: Given a main identifier of a GeoPackage that is the key column of the table without `prefix`, then the evidence has the hint `IDENTIFIER_IS_ROW_NUMBER`, because such numbers often change with every export. The value does not change.

**Both**
- [ ] AC-11: Given nothing to measure (no object that counts, or for uniqueness no identifier with a value), then there is no value, and the limitation is `NOTHING_TO_ASSESS`.
- [ ] AC-12: Given an invalid description or an unreadable dataset, then the record is as in PROJ-4 AC-21 and PROJ-5 AC-24: no value, one limitation, and the errors in the evidence.
- [ ] AC-13: Given the plug-in JAR after this feature, then it has the checks with the definitions, and the tests of PROJ-3 for manifest, pins and content pass with two checks. Each definition says what is read, what is counted, when there is no value, what the evidence holds, and what it does not say. None of them names a data model, a theme or INSPIRE.
- [ ] AC-14: Given the example of parks and trees as GML and as GeoPackage, when the checks run through the harness, then value, details and the number of gaps are the same for both.
- [ ] AC-15: Given 100,000 objects with composed identifiers of 100 characters and a prefix, when uniqueness is measured in a Java process with 256 MiB of heap, then it succeeds within 90 s on the CI runner (measured around the check, median of 3 runs).

## Edge Cases
- EC-1: Every table numbers from 1, no prefix → objects with the same number in two tables are `NOT_UNIQUE_IN_DATASET`; with a different prefix per type they are unique.
- EC-2: Two entries of the description for the same object type in two files → main identifiers must be unique over both.
- EC-3: Three objects share an identifier → three gaps, each with the number 3.
- EC-4: A composed identifier with one empty field → empty, as in PROJ-5 AC-17; it counts for completeness and not for uniqueness.
- EC-5: The same value as main identifier of one object and further identifier of another → no conflict.
- EC-6: The prefixes `a` and `a/` with the values `/1` and `1` → the same identifier, so not unique.
- EC-7: A model with an identifier that `properties` does not locate, and two additions with the role `id` → the first addition is the main identifier, the second a further one.
- EC-8: A model file with two properties of the role `id` → still `MODEL_INVALID`.

## Load and limits
- **Expected load:** up to 100,000 objects, as PROJ-5.
- **Limits:** 90 s and 256 MiB (AC-15).

## Technical Constraints
- _None_

## Open Questions
- [ ] _none_

## Product Decisions
- **One main identifier unique in the whole dataset, further ones within their type** (2027-01-01).
  - Rejected: everything within its object type only, because at least one identifier should name an object without doubt.
  - Rejected: everything in the whole dataset, because internal numbers of a table need not be.
- **Several identifiers through additions** (2027-01-01, after the review of PROJ-4): national data often has a number and a worldwide identifier side by side. Additions explain data and are no model of their own, so the rule of the standard for a model does not bind them.
  - Rejected: only one identifier per object type, because further ones could then not be measured, and describing them would make the whole description invalid.
- **A prefix in the description** (2027-01-01): like the namespace of INSPIRE identifiers. One line instead of a change of the data, and identifiers become unambiguous beyond the dataset.
  - Rejected: only what is in the data counts, because national databases would have to add a column for this check.
- **Objects with a geometry or an identifier count** (2027-01-01): Article 7 speaks of spatial objects. A code table without identifiers should not lower the result.

## Accepted cost drivers
- _None_
