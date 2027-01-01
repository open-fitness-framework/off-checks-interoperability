# PROJ-8: Documentation of Elements and Codes

**Status:** Planned
**Created:** 2027-01-01

Three measurements: how many key elements are explained, how many of all elements, and how many of the codes in use.

## Dependencies
- PROJ-3 (Plug-in wiring): evidence writer, extended here so that it can show a code
- PROJ-4 (Dataset description): models, additions, kinds of properties, codes
- PROJ-5 (Reading datasets): elements, their values, codes in use. This feature adds the number of different values of a text element.

## User Stories
- As someone who uses data from another country, I want every important column and code to be explained, so that I do not have to ask.
- As a data provider, I want to see exactly which columns and codes lack an explanation, so that I can add a line for each.
- As a data provider, I want to see the share for all elements too, without having to reach it, so that I know what else would help.
- As a profile author, I want to require key elements only, so that the requirement follows the wording "key semantic elements" of Article 7.

## Out of Scope
- Whether an explanation is good, correct or understandable
- Whether mandatory elements of a core model are present (PROJ-23)
- Following addresses of definitions or code lists
- Languages of explanations

## Acceptance Criteria

**What counts**
- [ ] AC-1: Given a dataset, then the elements that count are every described object type, every element of these types that occurs in the data, and every nested element that the description names (PROJ-5 AC-8 to AC-10). A property with a part that the description names, in `from`, `via` or `additions`, does not count itself; only its named parts do. So an address with street and town is two elements in GML, as it is in a GeoPackage.
- [ ] AC-2: Given an element, then it is a **key element** if it is an object type, or its kind is `identifier`, `geometry`, `relation`, `code`, `measurement` or `unnamed`, or if the description does not mention it. Elements of the kinds `text` and `time` are never key elements.
- [ ] AC-3: Given the fields of a composed value, or the property or part that holds a link (`via`), then they count as explained when the property of the model or the addition they belong to is explained.

**When something is explained**
- [ ] AC-4: Given an element, then it is explained if the `description` or the `title` of its model property or addition says more than its name. It does not if the text, compared without case, spaces and characters other than letters and digits, equals the name in the data, the name in the model or, for a `description`, the `title`.
- [ ] AC-5: Given an element of the type number that is not an identifier, relation or code, then it is explained only if it also has a unit (`x-ogc-unit`). The unit `1` states that it has none.
- [ ] AC-6: Given a code in use, then it is explained if it stands for a code of the model, or is a code of an addition, that has a `title` or `description` which says more than the code itself, compared as in AC-4.

**The three measurements** (version 0.1)
- [ ] AC-7: Given the elements of a dataset, when `key-element-documentation` runs, then its value is the number of explained key elements divided by the number of key elements. `details` has both numbers and the same two numbers for all elements.
- [ ] AC-8: Given the elements of a dataset, when `element-documentation` runs, then its value is the number of explained elements divided by the number of all elements, with the same four numbers in `details`.
- [ ] AC-9: Given the codes in use, when `code-documentation` runs, then its value is the number of different explained codes divided by the number of different codes, counted per element. `details` has both numbers, and the number of objects with and without an explained code.

**Evidence**
- [ ] AC-10: Given an element without explanation, then it is exactly one gap, the first that applies: `NOT_DESCRIBED`, `NO_EXPLANATION`, `REPEATS_NAME`, `UNIT_MISSING`, with object type and element, and whether it is a key element. `key-element-documentation` lists only key elements.
- [ ] AC-11: Given a code without explanation, then it is a gap `CODE_NOT_EXPLAINED` with object type, element, **the code itself**, the number of objects that use it and the address of the first. The cause is named: no target in `codes`, or the target has no explanation.
- [ ] AC-12: Given the evidence writer, then a code can be written only for an element of the kind `code`, with at most 50 characters: a longer code is cut at its end and gets `…` there; a longer address (`http:`, `https:` or `urn:`) is cut at its beginning, because its end holds the code. For every other element there is still no way to write a value. The marker test of PROJ-3 covers this: a marker in a code column may appear in evidence, a marker in any other column must not.
- [ ] AC-13: Given an element of the kind `text` with at most 20 different values in at least 100 objects with a value, then the evidence of the two measurements of elements has the hint `LOOKS_LIKE_CODES` with the number of different values, without the values.
- [ ] AC-14: Given this feature, then the decision record `PROJ-3-evidence-only-through-the-writer.md` is replaced by a new one with the exception for codes, as decided here, and `docs/design-system.md`, `docs/stack.md`, `docs/architecture.md`, `docs/operations.md` and `CLAUDE.md` agree with it.
- [ ] AC-20: Given a property of which the description names some parts but not all, then the evidence of the two measurements of elements has the hint `PARTS_NOT_DESCRIBED` for every innermost part that has a value and is not named, with object type, path and the number of objects. Attributes get no hint. The value does not change.

**All three**
- [ ] AC-15: Given no element, or for codes no code in use, then there is no value, and the limitation is `NOTHING_TO_ASSESS`.
- [ ] AC-16: Given an invalid description or an unreadable dataset, then the record is as in PROJ-4 AC-21 and PROJ-5 AC-24: no value, one limitation, and the errors in the evidence.
- [ ] AC-17: Given the plug-in JAR after this feature, then it has the checks with the definitions, and the tests of PROJ-3 for manifest, pins and content pass with three more definitions. Each definition says what is read, what is counted, when there is no value, what the evidence holds, and what it does not say. None of them names a data model, a theme or INSPIRE.
- [ ] AC-18: Given the example of parks and trees as GML and as GeoPackage, when the checks run through the harness, then value, details and the number of gaps are the same for both.
- [ ] AC-19: Given an example with a class column whose codes are `1`, `2`, `3`, `4` and `99`, of which `99` has no target, and 24 of 340 objects use it, then `code-documentation` has the value `0.8`, and its only gap shows the code `99` and the number 24.

## Edge Cases
- EC-1: An object type without any explanation but with explained elements → one gap for the type.
- EC-2: The title is "Width", the description "Width" → `REPEATS_NAME`. Title "Width", description "Width of the carriageway" → explained.
- EC-3: The name is `V_MAX`, the title "Speed limit", no description → explained, if it has a unit.
- EC-4: A code list only given by address (`x-ogc-codelistUri`) → its codes are not explained, because nothing is fetched.
- EC-5: The same undescribed column in two object types → two gaps.
- EC-6: A model property that the data does not have → no element of the data, so it does not count here.
- EC-7: A code of more than 50 characters, or with characters outside ASCII → cut to 50 characters as in AC-12, never inside a character, and written as valid JSON. Two codes that look the same after cutting stay two gaps.
- EC-8: A code column in which every object has a different value → every value is a code without explanation; the limit of 10,000 codes of PROJ-5 applies.
- EC-9: An element that is described but never has a value → it counts as an element.
- EC-10: A property of which no part is named → counts as one element, without a hint about its parts.
- EC-11: An addition explains `address`, another one `address/street` → only `address/street` counts.

## Load and limits
- **Expected load:** tens to hundreds of elements, up to a few hundred codes.
- **Limits:** the limits of the evidence (PROJ-3) and of reading (PROJ-5).

## Technical Constraints
- _None_

## Open Questions
- [ ] _none_

## Product Decisions
- **Key elements are required, all elements are measured** (2027-01-01, `/init`): close to "key semantic elements" in Article 7.
- **Text and dates are never key** (2027-01-01).
  - Rejected: key if every object has a value, because it asks for more work than the wording of Article 7.
  - Rejected: always key, because the two measurements would then be nearly the same.
  - The price: a code column declared as text escapes the requirement. The hint of AC-13 shows it.
- **An explanation has to say more than the name** (2027-01-01).
  - Rejected: any text counts, because a script that copies the names would reach 100 %.
  - Rejected: a minimum length as well, because it refuses good short explanations.
- **The evidence shows undocumented codes** (2027-01-01): providers see at once what to explain. Codes are short values of a category. This replaces the decision of PROJ-3 that no value from the data ever appears; it stays in force for everything else.
  - Rejected: only the place, because people would need access to the data.
- **Named parts count, not the property around them** (2027-01-01, issue #24): the same data gets the same share in GML and GeoPackage. Parts left out give a hint, so that nobody overlooks them.
  - Rejected: the property and its parts all count, because GML would get other and slightly better shares.
  - Rejected: no hint, because a provider could explain one part and leave out the others unnoticed.
- **What the description does not mention counts as key** (2027-01-01, `/init`): leaving something out must not make the task smaller.

## Accepted cost drivers
- _None_
