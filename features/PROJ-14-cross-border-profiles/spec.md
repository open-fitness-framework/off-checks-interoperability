# PROJ-14: Cross-Border Profiles and the Way from Data to Decision

**Status:** Planned
**Created:** 2027-01-02

## Dependencies
- PROJ-11 (Two datasets in one assessment), PROJ-12 (Connected crossings), PROJ-13 (Comparable classes)
- PROJ-9 (Example countries) and PROJ-10 (Release)

## User Stories
- As a visitor of the webinar I want to see one report about two countries that is enough for one purpose and not for another, and understand why.
- As the maintainer I want to show that each country has to correct exactly one small thing, and that then everything fits.
- As a data provider I want to order a check of my data together with that of my neighbour without writing code.
- As someone responsible for another border I want to know what I have to change to use the same profiles there.
- As an operator I want to install release 0.2 like 0.1 and keep the reports I have.

## Out of Scope
- Changes to data, definitions, models or the profile of release 0.1: they are published and stay as they are
- Profiles for real borders, and lists of their crossings
- Showing results on a map (portal) and routes (PROJ-19)
- Publishing to the public catalogue (PROJ-15)
- New parts of the release process; only what the new files need

## Acceptance Criteria

**Profiles**
- [ ] AC-1: Given `artifacts/profiles`, then it has two new valid `FitnessProfile` documents of OFF 0.3, version 0.1:
  - *INSPIRE Seamless Use – Cross-Border Roads (proposal), example Auria–Borea*, id `https://open-fitness-framework.org/profiles/seamless-use-cross-border-roads-proposal/auria-borea/0.1`
  - *Cross-Border Overview Map of Roads (proposal), example Auria–Borea*, id `https://open-fitness-framework.org/profiles/cross-border-overview-map-proposal/auria-borea/0.1`
- [ ] AC-2: Given both, then they have the same four requirements with the same definitions and parameters, so that one report serves both, and differ only in the limits:

  | Requirement | Definition | Parameters | Roads | Overview map |
  |---|---|---|---|---|
  | `common-reference-system` | `common-reference-system` | – | 1 | 1 |
  | `identifiers-unique-together` | `combined-identifier-uniqueness` | – | 1 | 1 |
  | `crossings-connected` | `connected-crossings` | the list Auria–Borea, road link 0.1, tolerance 5 m, search radius 50 m | 1 | at least 0.9 |
  | `classes-comparable` | `comparable-crossing-classes` | the same list and model, search radius 50 m, the INSPIRE list of functional road classes | 1 | at least 0.9 |

- [ ] AC-3: Given each requirement, then its description says in one to three sentences what is required, why, and its source: Article 7(1)(a), (b) or (c), combined and cross-border use, or "proposed by this project". Limits, tolerance and search radius are marked as proposals of this project.
- [ ] AC-4: Given each profile, then its purpose says that the countries are invented, that the Directive is not adopted yet, names the Council document (17183/26), and says that FIT is no statement of legal compliance. The name of the profile says that it is an example.
- [ ] AC-5: Given the profiles, then the digests of definitions, model and list come from the generator, and a test compares them with the files.

**From data to decision**
- [ ] AC-6: Given the published files of Auria and Borea in the folders `auria` and `borea` of one dataset version, without any change, when they are assessed with the released `ofe` JAR on the command line, the packaged plug-in and the profile for roads, then the signed report is verified and evaluated with off-core as in PROJ-9 AC-13 and gives:

  | Data | Common system | Identifiers | Connected | Comparable | Roads | Overview map |
  |---|---|---|---|---|---|---|
  | Auria 1 and Borea 1 | 1 | 1 | 0.9 | 0.9 | NOT_FIT | FIT |
  | Auria 2 and Borea 1 | 1 | 1 | 1 | 0.9 | NOT_FIT | FIT |
  | Auria 1 and Borea 2 | 1 | 1 | 0.9 | 1 | NOT_FIT | FIT |
  | Auria 2 and Borea 2 | 1 | 1 | 1 | 1 | FIT | FIT |

- [ ] AC-7: Given Auria 1 and Borea 1, then both decisions are made from the same report.
- [ ] AC-8: Given the evidence of Auria 1 and Borea 1, then it has exactly two gaps in all: crossing 4 with the distance and the addresses of both roads, and crossing 7 with the code `99` of Borea. Crossings that are in order are counted, not listed.
- [ ] AC-9: Given four small variants of version 2, made in the test, then each misses exactly one requirement of the profile for roads: latitude and longitude of Auria exchanged at one road that does not end at a crossing; both datasets with one identifier in common; a road end moved by 6 m; a code without explanation at a crossing.
- [ ] AC-10: Given Auria 1 and Borea 1, when they are assessed in the check runner in CI, then the records are the same as on the command line, except for ids, times and signatures.
- [ ] AC-11: Given an assessment of both countries on the command line, then it takes at most 30 s on the CI runner (measured around the process, median of 3 runs).
- [ ] AC-12: Given the seven requirements and four datasets of release 0.1, then their results and decisions are the same as in PROJ-9.

**For people**
- [ ] AC-13: Given `artifacts/examples/roads/README.md`, then it has a part "Both countries together" with the table of AC-6 in plain words, the two gaps with what each country corrects, and the public addresses of the files with the paths they get in an order (`auria/…`, `borea/…`). The sentence that checks for both follow later is gone.
- [ ] AC-14: Given the folder `artifacts/examples/roads/orders`, then it has one complete order for the OFE for each of the four combinations of AC-6, with the addresses at the tag of this release. `scripts/release/prepare` writes the version into them, and the build fails if an address does not belong to a file of the repository. A test submits none of them but checks each against the order format of the OFE 0.4.0.
- [ ] AC-15: Given a guide `docs/cross-border.md` of at most 120 lines, then it says what the four checks measure, how to assess two datasets together with the released `ofe` on the command line, how to read the evidence, and how to use the profiles for another border: write a list of crossings, copy the profile, change id, name, list and digest, with the command that prints a digest. It recommends to assess only the border region and not whole countries, and says how to cut it: whole links, never cut in two, and wide enough that the roads of each side stay connected with each other, which the hint `SEPARATE_PARTS` shows. Every command in it runs in a test.
- [ ] AC-16: Given `README.md`, then it names the cross-border checks and profiles and links the guide; it stays below 180 lines.

**Release 0.2**
- [ ] AC-17: Given the release files of 0.2.0, then the plug-in has eleven checks, the pack descriptor names eleven definitions and three profiles, and the archive has the list of crossings and its schema. The section of the release notes lists all of them, and the two statements about the profiles are still there.
- [ ] AC-18: Given release 0.2.0, then every definition, profile, model and schema of 0.1.0 is still in it, byte for byte (`src/build/recorded-documents.json`).
- [ ] AC-19: Given the runbook, then "Try a rehearsal version" has one more step: order both countries together with an order of AC-14, and compare the result with AC-6. It also covers the upgrade: 0.1.0 is installed, 0.2.0-rc.N is installed over it, and a report from before can still be evaluated. _(carried out by the maintainer after the merge, before the release)_
- [ ] AC-20: Given `CHANGELOG.md`, then "Unreleased" says what 0.2 adds, in the words of people who use it, and the table of supported OFE versions has an entry for 0.2.

## Edge Cases
- EC-1: Someone orders only one country with a cross-border profile → three requirements have no value, with `SECOND_DATASET_MISSING` or `TWO_NETWORKS_NEEDED`; the decision is not FIT. The guide says so.
- EC-2: Someone uses the example profiles for other data → every crossing is `ROAD_MISSING`; the name of the profile and the guide say that they are examples.
- EC-3: The folders have other names → the results are the same.

## Load and limits
- **Expected load:** the example networks, about 690 links together; larger networks are covered by PROJ-11 to PROJ-13.
- **Limits:** 30 s per assessment (AC-11).

## Technical Constraints
- **Published documents never change** (`docs/decisions/PROJ-10-recorded-documents-never-change.md`), and examples, index and digests come from the generator (`docs/decisions/PROJ-9-examples-and-digests-only-from-the-generator.md`).

## Open Questions
- [ ] _none_

## Product Decisions
- **Two profiles for one report** (2027-01-02): the same data is good enough for a map and not yet for routing. That each user sets the limits is the message of the story.
- **The overview map has the same four requirements with 90 % for the crossings** (2027-01-02): easier to compare side by side.
  - Rejected: leaving out the identifiers, which a map does not need.
- **The names say "example Auria–Borea"** (2027-01-02): a profile names its list of crossings, so every border needs its own.
- **No combined data files** (2027-01-02): an order puts the published files of both countries into two folders; nothing is copied.
- **Ready-made orders** (2027-01-02): for the demo, the portal and everyone who wants to try it.
- **A rehearsal before the release** (2027-01-02): only a rehearsal can be installed on a stack before the new documents are final.
  - Rejected: releasing at once.

## Accepted cost drivers
- AC-14, ready-made orders (notable): kept, because an order for both countries has eight files with paths and addresses, and demo, portal and visitors need them (2027-01-02)
- AC-15, a guide whose commands are tested (notable): kept, because "how do we do this at our border?" will be the first question after the webinar (2027-01-02)
