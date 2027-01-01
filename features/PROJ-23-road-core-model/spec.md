# PROJ-23: Road Core Model and Mandatory Elements

**Status:** Planned
**Created:** 2027-01-01

Three things that belong together:

- **Road core model 0.1:** two small model files (OGC Schemas), road link and road node, derived from the INSPIRE specification for transport networks. Independent of any format and of any national model.
- **Descriptions for INSPIRE data:** ready-made dataset descriptions that say where the elements of the core are in INSPIRE road data, for GML 4.0 and 5.0.
- **A check** that measures how many of the mandatory values of a core model a dataset has. It knows nothing about roads: the profile names the core model.

## Dependencies
- PROJ-3 (Plug-in wiring): evidence, harness with pinned artifacts, definition pins
- PROJ-4 (Dataset description): model files, `properties`, composed and linked values, codes
- PROJ-5 (Reading datasets): numbers of values per element (AC-13 there), linked values (AC-18). This feature adds to the view the addresses of objects without a value, and to linked values the forms of references found in real data (AC-10, AC-22 to AC-25). It extends `linked` of the dataset description by `to` and by a list in `via`.

## User Stories
- As someone who combines road data of two countries, I want both to have the same few elements with the same meaning, so that I can use them together without studying two models.
- As a provider of INSPIRE road data, I want a finished description to start from, so that my work on harmonisation pays off at once.
- As a provider with a national model, I want to see which mandatory values are missing and for which roads, so that I can fill them in or explain where they are.
- As a profile author, I want to name the core model in the profile, so that nobody passes with a smaller model of their own.

## Out of Scope
- Whether a start or end node exists, and whether link and node meet in space (PROJ-11, PROJ-12)
- Comparing road classes of two datasets (PROJ-13)
- Whether the type of a geometry or value is the one in the model
- Documentation of elements and codes (PROJ-8); a code without explanation is still a value here
- Lanes, widths, speed limits, surface, names, road areas and other modes of transport
- Values that apply to a part of a link only
- Core models for other themes
- The profile itself and the example countries (PROJ-9)

## Acceptance Criteria

**The road core model**
- [ ] AC-1: Given the artifacts of this repository, then they contain two model files, valid according to PROJ-4, with exactly these properties:

  | Model | Property | What it is | Mandatory | In INSPIRE |
  |---|---|---|---|---|
  | road link | `id` | identifier (role `id`) | yes | `inspireId` |
  | road link | `geometry` | line (`geometry-linestring`, role `primary-geometry`) | yes | `centrelineGeometry` |
  | road link | `startNode`, `endNode` | references to a road node (role `reference`, `x-ogc-collectionId`) | yes | `startNode`, `endNode` |
  | road link | `functionalRoadClass` | code of `FunctionalRoadClassValue` | yes | `FunctionalRoadClass` |
  | road link | `formOfWay` | code of `FormOfWayValue` | no | `FormOfWay` |
  | road link | `nationalRoadNumber` | text | no | `Road`, `nationalRoadCode` |
  | road link | `europeanRouteNumber` | text | no | `ERoad`, `europeanRouteNumber` |
  | road node | `id` | identifier (role `id`) | yes | `inspireId` |
  | road node | `geometry` | point (`geometry-point`, role `primary-geometry`) | yes | `geometry` |
  | road node | `formOfRoadNode` | code of `FormOfRoadNodeValue` | no | `formOfRoadNode` |

- [ ] AC-2: Given the two files, then their addresses (`$id`) are `https://open-fitness-framework.org/models/road-core/0.1/road-link.json` and `…/road-node.json`, "mandatory" is expressed with `required`, and both files, all properties and all codes have a `title` and a `description` that says more than the name (PROJ-8 AC-4).
- [ ] AC-3: Given the three code lists, then the codes (`const`) are the full addresses of the entries in the INSPIRE registry, `x-ogc-codelistUri` names the list, and `title` and `description` are the label and definition of the registry: 10 road classes, 12 forms of way, 8 forms of road node.
- [ ] AC-4: Given the exports of the three code lists, then they are in the repository with address, date and SHA-256, a script fetches them and writes the codes into the model files, and a test without network shows that model files and exports agree. Nothing is fetched in the build or by a check.
- [ ] AC-5: Given `NOTICE`, then it names the INSPIRE registry and the data specification on transport networks (D2.8.I.7) with source, date, the terms CC BY 4.0 and what was changed.

**Descriptions for INSPIRE data**
- [ ] AC-6: Given the artifacts, then they contain one dataset description each for INSPIRE road data in GML 4.0 and 5.0, in which a provider only has to fill in title, language, file name and reference system. They locate all eleven properties of AC-1, with the identifier composed of namespace and local id, and road class, form of way and both road numbers as linked values.
- [ ] AC-7: Given these descriptions, then every other direct property that the INSPIRE schemas allow for a road link and a road node is explained under `additions`, with the definition from the specification. A test compares the list with the property names of the schemas, kept as a list with their source.
- [ ] AC-8: Given codes in the data, then the description maps them to the core: the plain values of 4.0 (`mainRoad`), and the addresses of 4.0 and 5.0, with `http` and with `https`.
- [ ] AC-9: Given a small test dataset for each version with 5 road links and 4 road nodes, in which every property of AC-1 has a value for every object, when it is assessed with the description, then all properties are found and the check has the value 1. Both files are valid against the published INSPIRE schemas; the QA report shows the result.
- [ ] AC-10: Given an object of a dataset that refers to several others with the property named in `via`, for example a road with many links, then each reference counts (PROJ-5 AC-18).
- [ ] AC-22: Given a reference in GML (`xlink:href`), then the name it refers to is the text after the last `#`. Without `#` it is the value of the parameter `ID` if the reference is a web address that has one (in any case, decoded), and otherwise the whole text. So `#RoadLink_1`, `https://example.org/wfs?…&ID=RoadLink_1#RoadLink_1`, `https://example.org/wfs?…&ID=RoadLink_1` and `RoadLink_1` all name `RoadLink_1`. Nothing is opened. Objects are still looked for only in the file of the reference (PROJ-5); a reference whose part before `#` is the relative name of another file finds nothing.
- [ ] AC-23: Given `linked`, then it may have `to`: the property of this object that the references name, as one name or path. Without `to` it is the `gml:id`, or for a GeoPackage the key column, as before. A name or path that does not exist is treated as in PROJ-5 AC-12.
- [ ] AC-24: Given `linked`, then `via` may be a list of one to five names or paths. The references in all of them count; the same object found twice counts once. The descriptions of AC-6 name `net:NetworkReference` and `net:LinkReference` this way.
- [ ] AC-25: Given references of a linked value that name no object of this object type, then the evidence of the check has the hint `REFERENCE_NOT_FOUND` with object type, property, their number and the address of the first object that has one. So a provider sees that the class is there but not connected. The value does not change.
- [ ] AC-26: Given the test data of AC-9 for GML 4.0 in three more forms, made in the test, then all properties are found and the check has the value 1: references as full web addresses with `#`, with `net:LinkReference`; the same without `#`; and references that are only the local id of the INSPIRE identifier while the `gml:id` is another, with `to` in the description. The published JSON Schema and the guide of PROJ-4 explain `to` and the list in `via`.

**The check** (`mandatory-element-completeness`, version 0.1)
- [ ] AC-11: Given the definition, then its only parameter is `models`: a list of 1 to 20 model files, each as `{"id": "<its $id>", "digest": {"algorithm": "sha-256", "value": "…"}}`, no `id` twice. The engine hands them to the check as pinned artifacts. An artifact that is not a valid model file gives no value and the limitation `MODEL_UNUSABLE`.
- [ ] AC-12: Given the parameter, then the object types that count are those of the description whose model has the same `$id` as one of the named models. What is mandatory is always read from the pinned model, never from the file that comes with the data. If the two files differ in content, the evidence has the hint `MODEL_DIFFERS`; the value does not change.
- [ ] AC-13: Given these object types, when the check runs, then the number of mandatory values is the number of objects times the number of mandatory properties of their model, added up, and the value is the share of them that are there. `details` has both numbers, and how many mandatory elements are complete, and of how many.
- [ ] AC-14: Given a value, then it is there if it counts as "with value" in PROJ-5 AC-13. Empty, empty with a reason, and a linked value that is not clear (`LINK_AMBIGUOUS`) are gaps. A code counts as there even if the description does not say what it stands for.
- [ ] AC-15: Given a named model that no object type uses, or whose object types have no objects, then it counts as if it had as many objects as the largest object type of the other named models, and all its mandatory values are missing. If no named model has objects, there is no value, and the limitation is `NOTHING_TO_ASSESS`.
- [ ] AC-16: Given gaps, then the evidence lists them with object type, property and what applies:
  - `OBJECT_TYPE_MISSING`: once per model, with the number of objects assumed;
  - `ELEMENT_NOT_LOCATED` (the description does not say where it is) and `ELEMENT_NEVER_FILLED` (no object has a value): once per object type and property, with the number of objects;
  - `VALUE_MISSING`, `VALUE_MISSING_WITH_REASON` and `VALUE_AMBIGUOUS`: with the address of each object.
- [ ] AC-17: Given 1,000 road links and 800 road nodes that have everything except the road class of 30 links, then the value is 6,570 divided by 6,600, `details` says 6 of 7 elements, and the evidence has 30 objects in one group.
- [ ] AC-18: Given the same data once as GML and once as GeoPackage with a national model and other names, when both are assessed against the road core, then value and details are the same.
- [ ] AC-19: Given an invalid description or an unreadable dataset, then the record is as in PROJ-4 AC-21 and PROJ-5 AC-24.
- [ ] AC-20: Given the plug-in JAR after this feature, then it has the check with the definition, and the tests of PROJ-3 for manifest, pins and content pass. Neither the JAR nor the definition names roads or INSPIRE; the core model is an artifact outside the JAR.

**For providers**
- [ ] AC-21: Given `docs/road-core-model.md`, then it explains in at most 120 lines what each property means, which are mandatory and why, how to use the INSPIRE descriptions, and how to map a national model, with an example. It says openly where the core asks for more than INSPIRE: start node, end node and road class. It also says that the INSPIRE road classes are ranks within one network ("the most important roads in a given network"), so the same class of two countries need not mean the same kind of road.

## Edge Cases
- EC-1: Two tables with road links, both described with the road link model → both count.
- EC-2: An object type with another model or only additions → ignored here.
- EC-3: A road link with two road classes for different parts → `VALUE_AMBIGUOUS`.
- EC-4: INSPIRE data that refers to links with another element than `NetworkReference` or `LinkReference`, for example `SimpleLinearReference` → the provider changes `via` in the description; the guide says how.
- EC-5: A road link that belongs to two roads with different numbers → no clear number; it is optional, so nothing changes.
- EC-6: The same data column for start and end node → allowed (PROJ-4 EC-5), both have values.
- EC-7: A provider removes a property from their copy of the model → it still counts as mandatory and is `ELEMENT_NOT_LOCATED`, with the hint `MODEL_DIFFERS`.
- EC-8: The provider's copy of the model differs only in line ends → the same content, no hint.
- EC-9: A named model without mandatory properties → contributes nothing. If this holds for all named models, `NOTHING_TO_ASSESS`.
- EC-10: Two objects have the same value in the property named by `to` → both get the linked value.
- EC-11: A reference that ends with `#` or is empty → names nothing and counts for the hint of AC-25.

## Load and limits
- **Expected load:** up to 100,000 objects, as PROJ-5; two models with 7 mandatory elements.
- **Limits:** none of its own; reading takes the time (PROJ-5 AC-29).

## Technical Constraints
- The core model uses OGC Schemas 1.0 (PROJ-4).
- Codes are the addresses of the INSPIRE registry, not a list of our own.

## Open Questions
- [ ] _none_

## Product Decisions
- **Start and end node are mandatory** (2027-01-01): combined use needs to know how roads connect. INSPIRE allows a link without them, so valid INSPIRE data can have this gap; the guide says so.
  - Rejected: optional, because connections would then rest on geometry alone, which is uncertain at bridges.
- **The road class is mandatory** (2027-01-01): the cross-border profile compares it. In INSPIRE it is an object of its own, which a dataset may leave out.
- **Form of way, road numbers and form of node are optional** (2027-01-01): a shared name and meaning for those who have them.
  - Rejected: road names, because they differ in language at the border and are hard to compare.
- **The profile names the core model** (2027-01-01): "FIT" then means the same for every dataset. The profile therefore applies to roads and is called *INSPIRE Seamless Use – Roads*; another theme gets the same profile with its own core.
  - Rejected: the description alone names the model, because a provider could pass with a smaller one.
  - Rejected: only the cross-border profile names it, because the rule would then not hold for a single dataset.
- **Every mandatory value counts** (2027-01-01): the result shows how much is done, and another profile can set a softer limit.
  - Rejected: complete elements count, because one missing value would look like a missing column.
- **A missing object type counts like the largest one** (2027-01-01): without it, a network without any nodes would reach 100 %.
- **INSPIRE GML 4.0 and 5.0** (2027-01-01): every provider of harmonised data can start at once.
  - Rejected: only 4.0, because others would have to adapt the file themselves.
- **References as they occur in real data** (2027-01-01): the Austrian road data refers with full web addresses and `LinkReference`, the Czech data with the local id alone. With `#` only, as in PROJ-5, neither would find a single road class, and harmonised data would look incomplete. The rule was tried on 7,624 and 1,000 real references and found all of them.
  - Rejected: guess the property a reference names, because a wrong match is worse than none; `to` says it openly.
  - Rejected: change PROJ-5, because it is finished and this feature extends links anyway.
- **`fictitious` is not in the core** (2027-01-01), although it is mandatory in INSPIRE: it says how a line was drawn, which national models rarely record. The INSPIRE descriptions explain it as an addition.

## Accepted cost drivers
- AC-22 to AC-26, references as in real data (notable): kept, because providers will try their own data after the webinar (2027-01-01).
- AC-6 to AC-9, descriptions for two versions of INSPIRE GML (notable): kept, because harmonised data should have the easiest start (2027-01-01).
- AC-3 and AC-4, codes from the registry with a comparison (notable): kept, because a wrong copy would change the meaning of the data (2027-01-01).
