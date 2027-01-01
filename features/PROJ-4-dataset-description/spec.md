# PROJ-4: Dataset Description

**Status:** Planned
**Created:** 2027-01-01

Two kinds of files describe a dataset, both independent of its format:

- **Model:** what an object type is and what its properties mean, in the open standard [OGC API – Features – Part 5 / Common – Part 3: Schemas 1.0](https://docs.ogc.org/is/23-058r2/23-058r2.html) (OGC 23-058r2, approved 30 April 2026), called "OGC Schemas" below. It is JSON Schema with a few additions for geospatial data. One file per object type, written once and used by many datasets.
- **Dataset description:** one small file next to the data, `dataset-description.json`. It says which coordinate reference system the data uses and where each element of the model is in the data, and explains what the model does not cover.

## Dependencies
- PROJ-3 (Plug-in wiring): evidence file, test harness, sample plug-in
- off-core 0.3.0: strict JSON (syntax, duplicate members, limits). Used as it is.
- OGC Schemas 1.0 (OGC 23-058r2)

## User Stories
- As a data provider, I want to describe my dataset in one small file without changing my data, so that others can understand it and the checks can measure it.
- As a data provider who uses a common data model, I want to point to its description instead of explaining every property again, so that following a shared model saves me work.
- As a data provider, I want a clear message with the exact place when I make a mistake, and no message for what I have not filled in yet, so that I can start small.
- As the factory building PROJ-5 to PROJ-8, I want one view of a description, already checked, so that no check reads these files on its own.
- As an author of a data model, I want to use an open standard that other tools read too, so that the model is useful beyond these checks.

## Out of Scope
- Reading the data, and comparing the description with it: unknown columns, prefixes or object types, missing values (PROJ-5)
- Measuring how complete the description is (PROJ-8) and whether mandatory elements are present (PROJ-23)
- The road core model and the description of the INSPIRE road model (PROJ-23), the example datasets (PROJ-9). This feature uses a small invented model of parks and trees.
- Deciding whether an explanation is good
- Explanations in several languages in one file
- Values over more than one link, calculations, conditions and conversions of units
- Reading explanations from GML schemas, tables of a GeoPackage, GeoDCAT-AP or hale schema definitions (PROJ-21)
- Fetching anything from the network, including code lists and definitions named by address
- A tool that creates a first description from the data

## Acceptance Criteria

**Finding the description**
- [ ] AC-1: Given a snapshot with several files, when the reader runs, then every folder that holds a file named exactly `dataset-description.json` is one dataset, and its path is the folder's path (`.` for the top folder).
- [ ] AC-2: Given no such file, or a snapshot that is a single file, then the result is the error `DESCRIPTION_MISSING`. Given a dataset folder inside another one, then the result is `DESCRIPTION_NESTED` with both paths.
- [ ] AC-3: Given a file named in a description (data or model), then its path is relative to the description's folder, uses `/`, has no `.` or `..` segment and no leading `/`, and names a file of the snapshot; otherwise the result is `FILE_PATH_INVALID` or `FILE_NOT_FOUND` with the path.

**The dataset description**
- [ ] AC-4: Given a dataset description, then it is a JSON object with the required members `format` (`https://open-fitness-framework.org/formats/dataset-description/0.1`), `title`, `language` (BCP 47, for example `de`) and `objectTypes` (a list, not empty), and the optional members `crs` and `namespaces` (prefix to address, for XML). A missing required member gives `MEMBER_MISSING`, another value of `format` gives `FORMAT_UNKNOWN`.
- [ ] AC-5: Given no `crs`, then the description is read, and the missing statement is available to the checks as a gap. Given a `crs`, then it is an address of the form `http://www.opengis.net/def/crs/EPSG/0/<code>`; anything else gives `CRS_INVALID`.
- [ ] AC-6: Given an entry of `objectTypes`, then it has `file` (a data file) and `source` (the name of the object type or table in that file), and optionally `model` (a model file), `properties` and `additions`. Two entries with the same `file` and `source` give `OBJECT_TYPE_DUPLICATE`.
- [ ] AC-7: Given `properties`, then each member is the name of a property of the model file, and its value says where it is in the data: `from` (one name or path). A nested property of the model (AC-27) is named by its path of model names, separated by `/`, for example `"address/street": {"from": "STREET"}`. A name or path that the model does not have gives `PROPERTY_UNKNOWN`; `properties` without `model` gives `MODEL_MISSING`.
- [ ] AC-8: Given a property that consists of several fields, then `from` is a list of two to five names or paths, and `separator` the text between them (for example `/`, may be empty). A list without `separator` gives `SEPARATOR_MISSING`.
- [ ] AC-9: Given a value that is stored on another object, then `linked` names that object type (`file`, `source`) and the property by which it points to this one (`via`), and `from` is a property of the linked object. `linked` inside `linked` gives `LINK_TOO_DEEP`.
- [ ] AC-10: Given a property with codes, then `codes` is an object that may say which code of the model each code of the data stands for: the member name is the code of the data, the value the code of the model. If the model names its vocabulary in `x-ogc-codelistUri`, then the value may be the full address of an entry or only the part after that address and `/` (for example `oak` for `https://example.org/trees/oak`). A value that the model does not list gives `CODE_UNKNOWN`, unless the model only refers to its codes. An empty value is a code without target, so a gap; a code of the data without an entry is no error.
- [ ] AC-11: Given elements that the model does not cover, then `additions` explains them: each member is a name or path in the data, and its value is a property in the form of OGC Schemas. An entry of `objectTypes` may have only `additions` and no model, with `title` and `description` for the object type itself.
- [ ] AC-12: Given the same element of the data in `properties` and in `additions`, then the result is `ELEMENT_DUPLICATE` with both places.

**Model files**
- [ ] AC-13: Given a model file, then it is a JSON Schema document of `type` `object` for one object type, and the reader takes from it: `title` and `description` of the type; for each of `properties` its `title`, `description`, `type` and `format`; `required`; codes as `oneOf` with `const`, `title` and `description`, or as `enum`; and the additions `x-ogc-role`, `x-ogc-unit`, `x-ogc-unitLang`, `x-ogc-definition`, `x-ogc-codelistUri`, `x-ogc-nullValues` and `x-ogc-collectionId`.
- [ ] AC-14: Given a model file, then these rules of OGC Schemas are checked, and a violation gives `MODEL_INVALID` with the place and the rule: `$schema` is `https://json-schema.org/draft/2020-12/schema`, and `$id` is an HTTP address (never opened); every property has `type`, except geometries, which have `format` `geometry-…` and no `type`; at most one property has the role `id`, and it is a string or an integer; `x-ogc-definition` and `x-ogc-codelistUri` are addresses.
- [ ] AC-15: Given a model file with `$ref`, then the result is `REFERENCE_NOT_ALLOWED`, and nothing is opened. Given other keywords of JSON Schema or other additions, then they are ignored, and the file stays valid.
- [ ] AC-16: Given a property of a model or an addition, then the reader derives its kind: `identifier` (role `id`), `geometry` (`format` `geometry-…`), `relation` (role `reference`), `code` (`oneOf` with `const`, `enum` or `x-ogc-codelistUri`), `measurement` (a number with `x-ogc-unit`), `time` (`format` `date` or `date-time`, or one of the roles `primary-instant`, `primary-interval-start` and `primary-interval-end`), `text` (any other string or a boolean). A number without unit that is not a code has the kind `unnamed`. The first matching kind in this order counts.
- [ ] AC-17: Given codes that are only listed (`enum`) or only referred to (`x-ogc-codelistUri`), then the reader reports them as codes without explanation. The address is kept but never opened.

- [ ] AC-27: Given a property of a model or an addition of `type` `object`, or `array` with objects as items, that has `properties` of its own, then the reader offers these as nested elements with the property that contains them, in any depth up to 10. Given a name in `additions` that is a path into a property, then it explains a nested element. Nested elements are optional: one without an entry in `properties` is not located and never reported as missing.

**Mistakes and gaps**
- [ ] AC-18: Given a dataset description with a member this format does not know (`MEMBER_UNKNOWN`), a value of the wrong type (`VALUE_INVALID`), a member that occurs twice (`MEMBER_DUPLICATE`) or a syntax error (`SYNTAX_INVALID`), then the result is an error and never a guess. In model files only the last two apply besides AC-14 and AC-15. All errors of all files are reported in one run, up to 100, in the order of files and places.
- [ ] AC-19: Given an error, then it has a fixed code, the file, the place as a JSON Pointer (for syntax errors the position) and one English sentence that says what is expected. It contains no explanation text from the files. The place may contain a code of the data, because that is a member name in `codes`. Every code of this spec has a test with exactly one mistake.
- [ ] AC-20: Given something that is only not filled in (an explanation, a unit, a code without target, a property of the model without `from`, an object type without model), then there is no error, and the reader offers it to the checks as missing.
- [ ] AC-21: Given an invalid description, when a check that needs it is run through the harness, then its record has no value (for a test: `earl:cantTell` with `INCONCLUSIVE`), the limitation `DESCRIPTION_INVALID`, and an evidence file that lists the errors. This is shared by all checks and shown with the sample check.

**Limits**
- [ ] AC-22: Given a description or model file larger than 1 MiB, more than 200 object types in a dataset, more than 1,000 properties in an object type, more than 10,000 codes in a property, or an explanation longer than 10,000 characters, then the result is `LIMIT_EXCEEDED` naming the limit. Files exactly at each limit are read.
- [ ] AC-23: Given a description with 200 object types of 50 properties each, all with model files, when it is read on the CI runner, then it takes at most 2 s (median of 5 runs, without the first).

**What is published**
- [ ] AC-24: Given the artifacts of this repository, then they contain the JSON Schema of `dataset-description.json` with a plain English explanation for every member. Every example of this feature is valid against it, and every example with a mistake that a schema can express is not.
- [ ] AC-25: Given the example of parks and trees, then it has two model files and two datasets with the same model: one GML file and one GeoPackage, generated in the test, with different names, a composed identifier, a linked value, codes that are mapped and one that is not, and an addition. The reader gives the same model view for both.
- [ ] AC-26: Given `docs/dataset-description.md`, then it explains the format for data providers in at most 150 lines, with the example above, the smallest possible description, and a table of all error codes with what to do.

## Edge Cases
- EC-1: The smallest description: `format`, `title`, `language` and one object type with `file` and `source` → valid. Everything else counts as missing.
- EC-2: `dataset-description.json` with a byte order mark, CRLF or another encoding than UTF-8 → a byte order mark and CRLF are accepted, another encoding gives `ENCODING_INVALID`.
- EC-3: `Dataset-Description.json` or another spelling → not a description. If no correct one exists, the message of `DESCRIPTION_MISSING` names the similar file.
- EC-4: Two object types use the same model file with different sources, for example two road tables → allowed.
- EC-5: The same data element is used for two properties of the model → allowed.
- EC-6: Two codes of the data stand for the same code of the model → allowed.
- EC-7: A table or column name contains `/`, spaces or characters outside ASCII → kept exactly. How a name is split into a path depends on the format and is decided by PROJ-5.
- EC-8: An explanation is empty or has only spaces → it counts as missing, not as an error.
- EC-9: Numbers as codes: the member name `"1"` in `codes` stands for the number 1 in the data. If the model's property is an integer, the value may be written `1` or `"1"`.
- EC-10: `language` of the description and of a model differ → allowed. The standard has no member for the language of a model, so a model may state it with the addition `x-off-language`; without it, the language counts as not stated.
- EC-11: A model file is named but never used by an object type → ignored.

## Load and limits
- **Expected load:** a handful of object types with up to 50 properties each; code lists of up to a few hundred codes; two datasets in one snapshot for cross-border checks.
- **Limits:** the sizes of AC-22; 2 s for reading (AC-23).

## Technical Constraints
- Models use OGC Schemas 1.0 and not a format of our own, because providers, tools and the INSPIRE community can use the files beyond these checks. Internal formats such as hale schema definitions may be converted to it, outside this repository.
- No part of this feature names an object type, property or code of roads or INSPIRE.

## Open Questions
- [ ] _none_

## Product Decisions
- **A model independent of the format, in OGC Schemas** (2027-01-01): an approved open standard made for this purpose, based on JSON Schema. It has identifiers, geometry, references, units, codes and links to definitions.
  - Rejected: a format of our own for everything, because nobody else would read it.
  - Rejected: hale schema definitions, because they are internal to one product.
  - Rejected: reading explanations from GML schemas, because they rarely hold usable ones, and it is a large feature.
- **One shared core model for both countries** (2027-01-01): each dataset says where the elements of the core are in its own file. National elements are allowed and explained as additions. The core model itself is PROJ-23.
  - Rejected: each country describes its own model and only classes at the border are matched, because it does not show that both mean the same.
- **A file next to the data** (2027-01-01): works for every format and leaves the data untouched, and a report covers it by its checksum.
  - Rejected: inside the data file, because GML has no place for it.
- **Missing is a gap, wrong is an error** (2027-01-01): providers can start small, and a typing error never looks like a gap in the data.
  - Rejected: an incomplete description is refused, because providers would see nothing until all is filled in.
  - Rejected: mistakes are only hints, because results would then rest on guesses.
- **Codes of the data first, and shown in errors** (2027-01-01, issue #14): `codes` is the short form `{"<code of the data>": "<code of the model>"}`, and an error may show the code of the data in its place.
  - Rejected: the place ends at `codes` and the sentence gives the number of the entry, because providers would have to count.
  - Rejected: a list of pairs, because it is more to write for every code.
- **Models refer to the real vocabulary** (2027-01-01, issue #14): a model uses the addresses of the vocabulary's entries as its codes and names the vocabulary in `x-ogc-codelistUri`. Their titles and explanations are copied into the model, because the checks have no network.
  - Rejected: only the address of the vocabulary, without a copy, because the explanations could then not be read when a check runs.
- **The description says where a nested property of a model is** (2027-01-01, issue #16): the member of `properties` is a path of model names, and `from` its place in the data, as for every other property. So the model stays independent of the format.
  - Rejected: match nested properties by name, because the model would need the names of one format.
  - Rejected: ignore them in version 0.1, because JSON, GeoParquet and GML all have them.
- **Nested elements can be described, but need not be** (2027-01-01, added with PROJ-5): JSON, GeoParquet and GML all have them. A property counts as one element unless the description names its parts.
- **One language per file, named in the file** (2027-01-01): stays within the standard.
  - Rejected: several languages per text, because it needs an addition of our own that other tools ignore.
  - Rejected: English only, because national providers would have to translate first.
- **Kinds of properties follow from the standard** (2027-01-01): no kind has to be written by hand. The kind `technical` of the first design is dropped, because the standard has nothing for it.

## Accepted cost drivers
- AC-9, values on a linked object, one step (notable): kept, because INSPIRE stores the road class on an object of its own. Without it, a complete INSPIRE dataset would seem to miss a mandatory element (2027-01-01).
- AC-8, identifiers of several fields (notable): kept, because INSPIRE identifiers consist of a namespace and a local id. `off-checks-inspire-tn` has a tested solution (2027-01-01).
- AC-18 and AC-19, every mistake with its place (notable): kept, because providers write this file by hand (2027-01-01).
