# PROJ-12: Connected Crossings

**Status:** Planned
**Created:** 2027-01-02

## Dependencies
- PROJ-11 (Two datasets in one assessment): ends of lines in one system, distances
- PROJ-23 (Road core model): pinned models, names that references point to (AC-22 there)
- PROJ-9 (Example countries): the ten agreed crossings

## User Stories
- As someone who plans routes across a border I want to know at how many agreed crossings the roads of both countries really meet, and on which roads I get no further.
- As the one responsible for a road network I want to read at which crossing something is wrong, which road it concerns, and how far the ends are apart, so that I can correct it without searching.
- As a body that coordinates two countries I want the agreed crossings in one small public file, so that neither side decides alone what is counted.

## Out of Scope
- Comparing road classes (PROJ-13)
- Routes across the border and their lengths (PROJ-19)
- Finding crossings that are not on the list
- Roads that cross the border without ending there; the data of a country ends at its border
- Height, direction of travel, number of lanes, and whether a crossing is open
- More than two networks in one assessment
- Who publishes such lists in reality

## Acceptance Criteria

**List of crossings**
- [ ] AC-1: Given a list of crossings, then it is a GeoJSON file (`FeatureCollection` of points, longitude before latitude) with these further members: `format` (`https://open-fitness-framework.org/formats/crossings/0.1`), `id` (its address) and `title`. Every feature has an `id` of 1 to 50 characters of `[A-Za-z0-9._-]`, unique in the list, and may have a `title` in its `properties`. It can be opened as it is in common GIS software and web maps.
- [ ] AC-2: Given the repository, then it has a JSON Schema for the format, the list `artifacts/crossings/auria-borea-0.1.json` with the ten crossings of `Border` under the ids `1` to `10`, written by the generator of PROJ-9, and its entry in `artifacts/artifacts.json`.
- [ ] AC-3: Given a list that is missing, larger than 1 MiB, has more than 1,000 or no crossings, breaks the format or has another `id` than the parameter, then the check is `inconclusive`, without a value, with the limitation `CROSSINGS_UNUSABLE`, and the evidence says what is wrong and where.

**Check `connected-crossings`: what it is given**
- [ ] AC-4: Given the definition, then its parameters are exactly these: `crossings` (id and SHA-256 of the list), `links` (id and SHA-256 of the model whose objects are the links of the network), `toleranceMetres` (whole number, 1 to 100) and `searchRadiusMetres` (whole number, 1 to 1,000, not smaller than the tolerance). No parameter names a property.
- [ ] AC-5: Given the model of the links, then the check finds by itself what it needs: the property with the role `primary-geometry`, and exactly two properties with the role `reference` and the same `x-ogc-collectionId`, which are the nodes at both ends. A model without them gives `MODEL_UNUSABLE`.
- [ ] AC-6: Given a dataset version in which not exactly two datasets have an object type with this model, then the check is `inapplicable`, without a value, with the limitation `TWO_NETWORKS_NEEDED`.

**What is measured**
- [ ] AC-7: Given the network of a dataset, then two links are connected if they name the same node, compared by the name their references point to (PROJ-23 AC-22). The nodes themselves may be in another file or missing. The main network is the connected part with the most links; of several with the same number, the one with the first link in the order of the data.
- [ ] AC-8: Given a crossing, then the ends that belong to it are the ends of links of both networks that are at most `searchRadiusMetres` away from it. An end within the radius of several crossings belongs to the nearest.
- [ ] AC-9: Given a crossing, then it is connected if there is one end of each network, both belonging to this crossing and both on links of their main network, at most `toleranceMetres` apart. The distance is that between the two ends, never to the agreed point.
- [ ] AC-10: Given the list, then the value is the number of connected crossings divided by the number of all crossings of the list. The details have both numbers.

**What the evidence says**
- [ ] AC-11: Given a crossing that is not connected, then it is exactly one gap, with the id and the position of the crossing from the list, and the first code that applies:

  | Code | When | It also names |
  |---|---|---|
  | `ROAD_MISSING` | a network has no end within the radius | the folders of the networks concerned |
  | `NOT_ON_MAIN_NETWORK` | a network has ends there, but none of them on its main network | the network, the address of its nearest link, and the number of links of its part |
  | `TOO_FAR_APART` | the nearest two ends are farther apart than the tolerance | the distance in metres with two decimals, and for each side folder, object type and address of the link |

- [ ] AC-12: Given the evidence, then it treats both networks alike, names them in the order of their folders, and never says that one of them is wrong. It has the position of crossings from the list, and no coordinate of the data.
- [ ] AC-13: Given parts of a network that are not connected to its main network, then there is the hint `SEPARATE_PARTS` with their number for each network. Given links without usable ends (PROJ-11 AC-6), then the hint `LINE_WITHOUT_ENDS` with their number. Neither changes the value.
- [ ] AC-14: Given links in a reference system that PROJ-11 cannot convert, then the check is `inconclusive`, without a value, with the limitation `REFERENCE_SYSTEM_NOT_SUPPORTED`, and the evidence names the systems and numbers.

**Proof**
- [ ] AC-15: Given Auria 1 and Borea 1 with the list, 5 m and 50 m, then the value is 0.9, and the only gap is `TOO_FAR_APART` at crossing 4 with 14.99 m ± 0.02 m. Given Auria 2 and Borea 2, then it is 1, without a gap.
- [ ] AC-16: Given the two datasets in the other order of folders, then value and gaps are the same apart from the order of the networks.
- [ ] AC-17: Given small variants made in the test, then each gives exactly the expected gap: the road of one side at crossing 2 removed; the last link of Borea at crossing 3 named with a node of its own, so that it is separate; all nodes of Borea removed from the file, with the references kept (still 0.9 or 1 as before); tolerance 15 m (1 for version 1).
- [ ] AC-18: Given a crossing with two roads of each side, 20 m apart from each other, then the nearest pair on the main networks counts.
- [ ] AC-19: Given two networks with 100,000 links each and 1,000 crossings, made in the test, when the check runs in a Java process with 256 MiB of heap on the CI runner, then it ends within 120 s (measured around the check, median of 3 runs).

## Edge Cases
- EC-1: A link without one of its nodes → it is connected only through the other.
- EC-2: A link whose both ends are near the crossing → the nearer end counts.
- EC-3: The tolerance equals the distance → connected (at most).
- EC-4: Several object types of a dataset have the model of the links → together they are its network.
- EC-5: A network without any link → every crossing is `ROAD_MISSING`.
- EC-6: Two crossings of the list have the same position → allowed; an end belongs to the one that comes first in the list.
- EC-7: GeoJSON means WGS 84, the data ETRS89 → treated as the same, because the point only says where to look. The definition says so.

## Load and limits
- **Expected load:** tens to a few hundred crossings per border.
- **Limits:** 1,000 crossings, 1 MiB (AC-3); 120 s and 256 MiB (AC-19).

## Technical Constraints
- **The evidence may hold the id and the position of a crossing.** Both come from the pinned list, which is public, and not from the data. The record `docs/decisions/PROJ-8-evidence-shows-only-codes.md` stays in force for everything from the data; the build adds this kind of entry to it. Titles of crossings are free text and stay out.
- **No name of a data model in check or definition** (`docs/stack.md`): links and nodes are found by their roles in the pinned model.
- **The crossings come from `Border` through the generator** (`docs/decisions/PROJ-9-examples-and-digests-only-from-the-generator.md`).

## Open Questions
- [ ] _none_

## Product Decisions
- **The distance between the two roads counts, not that to the agreed point** (2027-01-02): a gap lies between both sides and is nobody's mistake alone; small errors of the point do not matter.
  - Rejected: each side at most 5 m from the point, because the point would then decide who is right, and the roads could be 10 m apart.
- **Tolerance 5 m, search within 50 m, both as parameters** (2027-01-02): at 18 real crossings between the Czech Republic and Austria in open data, 12 pairs of ends were at most 5 m apart, 17 at most 15 m, the farthest 37 m.
- **Connected to the main network** (2027-01-02): a piece of road at the border that leads nowhere helps nobody.
  - Rejected: any other road is enough; only the distance.
- **For real use a border region is enough** (2027-01-02): the guide of PROJ-14 recommends it. It has to be cut wide enough, because a narrow strip separates roads that are connected further inland; `NOT_ON_MAIN_NETWORK` and `SEPARATE_PARTS` then show this.
- **Nodes are compared by name and need not be in the data** (2027-01-02): the Austrian road data has its nodes in another file.
- **A missing road counts as a gap** (2027-01-02): the number of crossings is always that of the list.
  - Rejected: leaving such crossings out, because missing roads would improve the result.
- **GeoJSON for the list** (2027-01-02): every map can show it, and everybody can write it.

## Accepted cost drivers
- AC-19, two networks with 100,000 links each (dominant): kept, the same size as in release 0.1 (2027-01-02)
