# PROJ-9: Example Countries Auria and Borea, Profile and Test from Data to Decision

**Status:** Planned
**Created:** 2027-01-01

Two invented countries with road networks that look real, the profile *INSPIRE Seamless Use – Roads*, and the proof that data, checks, report and decision fit together with the released engine.

- **Auria** has harmonised its data with INSPIRE: GML 4.0, ETRS89 in degrees.
- **Borea** has a national road model of its own: GeoPackage, ETRS89 / UTM zone 32.

Both have done good work, and each has one small gap left.

## Dependencies
- PROJ-6, PROJ-7, PROJ-8, PROJ-23: the checks, the road core model, the ready-made description for INSPIRE GML 4.0
- PROJ-3: harness, tests with the released `ofe` on the command line and in the check runner
- **Two source extracts in the repository**, `artifacts/examples/roads/sources/auria.geojson` and `borea.geojson`, added by a pull request of the maintainer before the handover: main roads on both sides of the Czech–Austrian border, cut out with one rectangle for both countries, with a class from 1 to 4, and with source, date, terms and the steps of their preparation

## User Stories
- As a participant of the webinar, I want to see two networks that look like real ones, so that I recognise my own work in them.
- As a data provider, I want complete examples in both formats, so that I can copy the one that is closer to my data.
- As a profile author, I want a profile with a reason and a source for every requirement, so that I can discuss and adapt it.
- As a user of reports, I want the same data to lead to the same decision every time, so that I can trust the example.
- As a road authority whose open data is the basis, I want it to be clear that the gaps are invented, so that nobody takes them for mine.

## Out of Scope
- Checks for both networks together, the published list of crossings and the cross-border profiles (PROJ-11 to PROJ-14). The data for them is made here, including the gap at the border.
- Releasing and publishing (PROJ-10)
- The page that explains the reasons (PROJ-17)
- Other objects than roads and their nodes; speed limits, lanes, bridges
- Updating the examples when the sources change

## Acceptance Criteria

**The networks**
- [ ] AC-1: Given the two source extracts, when the generator in this repository runs, then it writes all files of AC-5 without network access. Running it twice gives the same bytes, and a test compares them with the files in the repository.
- [ ] AC-2: Given the generated networks, then the shapes of the roads are those of the sources, mirrored from east to west and moved as a whole, without scaling, into the open North Sea (between 6.0° and 7.9° east and 55.0° and 56.0° north). Auria lies north of the border, Borea south of it.
- [ ] AC-3: Given each network, then it has between 300 and 380 road links, and every link has a start and an end node that lie exactly at its ends. All links of a country are connected with each other. All identifiers, road numbers, classes, dates and other values are invented; no name, number or identifier of the sources is left.
- [ ] AC-4: Given the ten agreed crossings, which the generator holds as points, then in Borea and in version 2 of Auria exactly one road of each country ends at each of them, at most 1 cm away. In version 1 of Auria one road ends 15.0 m before its crossing (± 0.1 m), and the nine others as in version 2. At each crossing the roads of both countries have the same road class of the core model; at the crossing of AC-8 this holds for version 2 of Borea.

**The datasets**
- [ ] AC-5: Given `artifacts/examples/roads`, then it has the folders `auria/1`, `auria/2`, `borea/1` and `borea/2`. Each is a complete dataset with data file, `dataset-description.json` and copies of the two core models, at most 2 MB in total, and git never changes its bytes.
- [ ] AC-6: Given Auria, then the data has `RoadLink`, `RoadNode`, `FunctionalRoadClass`, `FormOfWay`, `Road` and `ERoad` objects of INSPIRE GML 4.0 and is valid against the published schemas (shown in the QA report). Its description is the ready-made one of PROJ-23 with title, language, file name and reference system filled in, and nothing else changed.
- [ ] AC-7: Given Borea, then the GeoPackage has one table of road sections and one of junctions, with short technical column names in capitals and at least four columns that the core model does not have, for example width in metres, surface, date of the last survey and maintenance region. Both tables have a column of their own for the identifier, with numbers from 1; the description gives each a `prefix`, so that identifiers are unique in the dataset (PROJ-6). Everything is explained in English. The road class is the only element with codes.
- [ ] AC-8: Given version 1 of Borea, then 24 road sections have the class `99`, one of them ends at a crossing, and the description does not mention `99`. Given version 2, then the GeoPackage is the same, byte for byte, and the description maps `99` to `secondClass` of the core, whose explanation then counts for it (PROJ-8 AC-6). The README of the examples tells the story behind it: former main roads that were handed over to the regions.
- [ ] AC-9: Given the two versions of Auria, then they differ only in the last point of one road link and in its node.

**The profile**
- [ ] AC-10: Given `artifacts/profiles`, then it has *INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)*, a valid `FitnessProfile` of OFF 0.3 with the id `https://open-fitness-framework.org/profiles/inspire-seamless-use-roads-proposal/0.1` and exactly these requirements. Each needs the value 1:

  | Requirement | Definition | Source |
  |---|---|---|
  | `identifiers-complete` | `identifier-completeness` | Article 7(1)(b) |
  | `identifiers-unique` | `identifier-uniqueness` | Article 7(1)(b) |
  | `spatial-reference` | `spatial-reference-consistency` | Article 7(1)(a) |
  | `key-elements-documented` | `key-element-documentation` | Article 7(1)(c) |
  | `codes-documented` | `code-documentation` | Article 7(1)(c) |
  | `mandatory-elements` | `mandatory-element-completeness` with the two road core models | proposed by this project, for combined use |

- [ ] AC-11: Given each requirement, then its description says in one to three sentences what is required, why, and its source. The profile says that the Directive is not adopted yet, names the Council document it refers to (17183/26), and says that FIT is no statement of legal compliance. Apart from complete coverage and an age of at most one year it sets no conditions for reports.
- [ ] AC-12: Given the profile, then its references to definitions and core models have the digests of the files in this repository, and a test compares them.

**From data to decision**
- [ ] AC-13: Given the four datasets, when each is assessed with the released `ofe` JAR on the command line, the packaged plug-in and the profile, then the signed report is verified with off-core, and its evaluation with off-core, a trust policy for the test key and a fixed time gives:

  | Dataset | Requirements met | Decision |
  |---|---|---|
  | Auria 1 and 2 | 6 of 6 | FIT |
  | Borea 1 | 5 of 6; `codes-documented` has the value 0.8 (4 of 5 codes) | NOT_FIT |
  | Borea 2 | 6 of 6 | FIT |

- [ ] AC-14: Given the evidence for Borea 1, then it has exactly one gap: the code `99` of the road class with 24 road sections.
- [ ] AC-15: Given six small variants of Borea 2, made in the test, then each misses exactly the requirement it is made for: an additional described table with geometries and no identifier; two sections with the same number; one geometry in another reference system; one column that the description does not mention; one code without explanation; one section without start node.
- [ ] AC-16: Given Auria 1 and Borea 1, when they are assessed in the check runner in CI, as in PROJ-3, then the records are the same as on the command line, except for ids, times and signatures.
- [ ] AC-17: Given each of the four assessments on the command line, then it takes at most 30 s on the CI runner (measured around the process, median of 3 runs).

**For people**
- [ ] AC-18: Given `artifacts/examples/roads/README.md` and `NOTICE`, then they say that the countries are invented, which open data the shapes come from, with the wording the sources ask for and links (ČÚZK; "Datenquelle: gip.gv.at"), CC BY 4.0, what was changed, and that both gaps were added by this project and say nothing about the data of the sources.
- [ ] AC-19: Given the generator, then it also draws a map of both networks with the border, the ten crossings and the road classes as one SVG file, without the names of real places. The README shows it.
- [ ] AC-20: Given `README.md`, then a provider finds in at most 150 lines: what the checks measure, how to describe a GeoPackage of their own, how to assess it with the released `ofe` on the command line, how to read the result, and links to the guides. Every command in it runs in a test with Borea 1.

## Edge Cases
- EC-1: The extract has more roads than needed, or parts that are not connected → the generator keeps the connected part with the crossings and, if there are still too many, leaves out the lowest classes first.
- EC-2: A road of the source does not end exactly at the border → its last stretch is bent to the agreed crossing; the bend is at most 500 m long.
- EC-3: Two roads of a country cross without a junction in the source, for example on a bridge → no node is added.
- EC-4: The core models change before release 0.1 → the copies in the datasets and the digests in the profile are written again by the generator, never by hand.
- EC-5: A newer release of the engine appears → the version of `pom.xml` stays.

## Load and limits
- **Expected load:** about 340 road links and 300 nodes per country.
- **Limits:** 2 MB per dataset (AC-5), 30 s per assessment (AC-17).

## Technical Constraints
- The data has to be usable from the tagged repository over HTTPS, one address per file, because the engine fetches data as a list of files.

## Open Questions
- [ ] _none_

## Product Decisions
- **Real shapes, moved and mirrored** (2027-01-01): the networks look real but match no map. The gaps are ours and must not seem to belong to a real authority.
  - Rejected: real places with other names, because everybody would recognise the border.
  - Rejected: networks drawn by a script alone, because they never look quite real.
- **Names Auria and Borea** (2027-01-01).
  - Rejected: Alderland and Birchland; Arboria; country A and B.
- **Czech data for Auria, Austrian for Borea** (2027-01-01): the first is published as INSPIRE GML, the second in a national model as GeoPackage. Only the shapes and a rough class are taken over.
- **About 340 road links per country** (2027-01-01): looks like a network, is assessed in seconds, and every gap can be found by a person.
  - Rejected: 50, because it looks like a toy; 5,000, because files and waiting times are too large for a live demonstration.
- **Both gaps are in the data from release 0.1 on** (2027-01-01): published versions never change, and release 0.2 uses the same files.
- **Small source extracts in the repository** (2027-01-01): the build needs no network and no large download.

## Accepted cost drivers
- AC-2 to AC-4, real shapes with exact crossings and connected networks (dominant): kept, because the audience should recognise its own work (2027-01-01).
- AC-13 to AC-16, tests with the released engine in two ways (notable): kept, because they are the proof for the webinar (2027-01-01).
