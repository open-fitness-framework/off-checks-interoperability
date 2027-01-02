# PROJ-13: Comparable Classes at Crossings

**Status:** Planned
**Created:** 2027-01-02

## Dependencies
- PROJ-12 (Connected crossings): list of crossings, network, and which ends belong to a crossing
- PROJ-8 (Documentation): codes in use, and how a description maps them to those of a model

## User Stories
- As someone who combines the road maps of two countries I want to know at how many crossings I can tell what kind of road goes on at the other side.
- As a data provider I want to read which code of mine nobody abroad can understand, and at which crossing that matters, so that one more line in the description solves it.
- As a data user I want to see where both sides classify the same road differently, without this being counted as a mistake.

## Out of Scope
- Whether a class is right, and which side is right if they differ
- Classes of roads that do not end at a crossing (`code-documentation` covers all codes)
- Limits for how far classes may differ
- Other comparisons at crossings, for example names, numbers or form of way: the check can compare any property with a code list, but release 0.2 has a profile for the road class only

## Acceptance Criteria

**Check `comparable-crossing-classes`: what it is given**
- [ ] AC-1: Given the definition, then its parameters are exactly `crossings`, `links` and `searchRadiusMetres` as in `connected-crossings`, and `codeList`, the address of a code list. There is no tolerance. No parameter names a property.
- [ ] AC-2: Given the model of the links, then the property to compare is the one whose `x-ogc-codelistUri` is `codeList`; `http` and `https` count as the same. If the model has none or several, the check gives `MODEL_UNUSABLE`.
- [ ] AC-3: Given unusable crossings, not exactly two networks, or a reference system that cannot be converted, then the check answers as `connected-crossings` does (PROJ-12 AC-3, AC-6, AC-14).

**What is measured**
- [ ] AC-4: Given a crossing, then the two links compared are those of the nearest two ends that belong to it, one of each network, both on their main networks; if a network has ends there but none on its main network, its nearest end counts. Their distance does not matter.
- [ ] AC-5: Given a link, then its class has a shared meaning if its value is one of the codes that the pinned model lists for this property, or if the description of its dataset maps it to one of them. The pinned model decides, not the copy next to the data.
- [ ] AC-6: Given a crossing, then it is comparable if the classes of both links have a shared meaning. They need not be the same.
- [ ] AC-7: Given the list, then the value is the number of comparable crossings divided by the number of all crossings of the list. The details have both numbers, and the number of comparable crossings at which the classes are equal.

**What the evidence says**
- [ ] AC-8: Given a crossing that is not comparable, then it is one gap for each side that is the cause, with id and position of the crossing and folder, object type and address of the link:

  | Code | When | It also names |
  |---|---|---|
  | `ROAD_MISSING` | a network has no end within the radius | the folder; there is no address |
  | `CLASS_MISSING` | the link has no value | – |
  | `CLASS_NOT_EXPLAINED` | the value has no shared meaning | the code in use, as in `code-documentation` |

- [ ] AC-9: Given a comparable crossing whose classes differ, then there is the hint `CLASS_DIFFERS` with the crossing and both shared codes, in the order of the folders. Its text says that the class is a rank within each network and that a difference is no mistake. It does not change the value.
- [ ] AC-10: Given the definition, then it says that equal classes do not mean equal roads, and that the check does not judge differences.

**Proof**
- [ ] AC-11: Given Auria 1 and Borea 1 with the list and 50 m, then the value is 0.9, and the only gap is `CLASS_NOT_EXPLAINED` at crossing 7, on the side of Borea, with the code `99`. Crossing 4, where the roads are 15 m apart, is comparable. Given Auria 2 and Borea 2, then it is 1, without a gap and without `CLASS_DIFFERS`.
- [ ] AC-12: Given a variant of version 2, made in the test, in which Borea maps its class `4` to `fourthClass`, then the value is still 1, and the hint `CLASS_DIFFERS` names the crossings 2 and 9.
- [ ] AC-13: Given a variant in which the link of Auria at crossing 5 has no class, then the value is 0.9 with the gap `CLASS_MISSING`.
- [ ] AC-14: Given the two networks of PROJ-12 AC-19, when the check runs under the same conditions, then it ends within 120 s (median of 3 runs).

## Edge Cases
- EC-1: Both sides have a class without meaning at the same crossing → two gaps, and the crossing counts once as not comparable.
- EC-2: A link has several different classes through linked objects → `CLASS_MISSING`, and the hint of PROJ-5 for ambiguous links.
- EC-3: A road is missing on one side, and the class of the other has no meaning → both gaps are listed.
- EC-4: The description maps a code to one that the pinned model does not have → no shared meaning.
- EC-5: A code of more than 50 characters → cut, as in PROJ-8.

## Load and limits
- **Expected load:** as in PROJ-12.
- **Limits:** 120 s and 256 MiB (AC-14).

## Technical Constraints
- **No name of a data model in check or definition** (`docs/stack.md`): the property is found through the address of its code list.
- **The pinned model decides** (`docs/decisions/PROJ-23-pinned-model-decides.md`).
- **The only value of the data in the evidence is the code** (`docs/decisions/PROJ-8-evidence-shows-only-codes.md`).

## Open Questions
- [ ] _none_

## Product Decisions
- **Comparable means that both sides have a shared meaning** (2027-01-02): INSPIRE defines the class as a rank within one network, so two correct networks may differ.
  - Rejected: exactly the same class, because at 6 of 18 real crossings between the Czech Republic and Austria the classes differ by one step; at most one step apart, because that limit would be our invention.
- **Differences are shown as a hint** (2027-01-02), so that users can decide for their purpose.
- **Independent of the tolerance** (2027-01-02): a road that ends 15 m too early still shows its class. So both checks name different gaps, and nobody has to correct one to see the other.
- **A missing road is a gap here too** (2027-01-02), as in PROJ-12.

## Accepted cost drivers
- AC-14, the same large networks (notable, as most of it comes with PROJ-12): kept (2027-01-02)
