# Design: PROJ-9 Example Countries Auria and Borea, Profile and Test from Data to Decision

**Spec:** [spec.md](spec.md)

**Architecture impact:** Key flows: one dataset from order to decision (was planned); Data and state: index of the pinned artifacts `artifacts/artifacts.json`; Interfaces: first profile and example data are provided (were planned), command that writes them again; Cross-cutting: tests from data to decision with a trust policy made at test time; records: new `docs/decisions/PROJ-9-examples-and-digests-only-from-the-generator.md`. No building block of the plug-in changes.

## A) Components
```
Published files (artifacts/, never in the JAR)
+-- profiles/                      the profile with six requirements
+-- artifacts.json                 index: core models and profile with digest and path
+-- examples/roads
    +-- sources/                   the two extracts (exist)
    +-- auria/1, auria/2           auria-roads.gml, description, models/
    +-- borea/1, borea/2           borea-roads.gpkg, description, models/
    +-- map.svg                    generated map
    +-- README.md, NOTICE          story, credits, what is invented

Generator (test sources, never in the JAR)
+-- plane                          mirrors and moves the shapes, metres and degrees
+-- network                        selection, nodes, crossings, the bend at the border
+-- Auria                          roads, numbers, INSPIRE GML
+-- Borea                          national attributes, class 99, GeoPackage
+-- map                            SVG
+-- digests                        copies of the models, index, digests in the profile

Tests
+-- examples                       files equal the generator's; networks, profile, credits, README
+-- command line                   four datasets, six variants, time, commands of the README
+-- check runner (Docker, CI)      Auria 1 and Borea 1

Script
+-- scripts/generate-road-examples writes all generated files again
```

## B) Data Model
Nothing is stored at runtime. Each example dataset is a folder with a data file, its description and both core models.
- **Auria:** road links, nodes, classes, forms of way, national roads and two E-roads in INSPIRE GML 4.0, degrees with seven decimals.
- **Borea:** tables `STR_ABS` (sections) and `STR_KNO` (junctions), metres with three decimals. Besides the core: width, surface, last survey, maintenance depot, height of a junction.
- **Crossings and border:** fixed points in the generator. They are the agreed places; both networks are bent to them.

## C) Technical Decisions
- **Shapes keep their size** (AC-2): both networks are drawn on a flat map around the middle of the source, mirrored there, and placed around a middle in the North Sea. Lengths change by less than 0.02 %.
- **The bend at a crossing is spread over at most 400 m** (AC-4, EC-2): the two sources differ there by up to 14 m, so nobody sees a kink.
- **The gap of 15 m is at another crossing than class `99`** (AC-4, AC-8): together the two countries then have two different gaps at two crossings, as the briefing says.
- **Where the classes of both sides differ, both links get the more important one** (AC-4): a main road does not end at the border as a side road.
- **The generator is Java in the test sources** (AC-1): the same SQLite library as in the tests writes the GeoPackage, so bytes are the same everywhere, and nothing of it gets into the JAR.
- **Trigonometry with Java's strict functions** (AC-1): same last digit on every processor.
- **The test that compares is also the way to write:** the script runs it with a switch (AC-1, EC-4).
- **The index `artifacts.json` comes now** (AC-13, AC-20): the engine needs it to find the core models that the profile names. The release (PROJ-10) uses it as it is.
- **Surface and depot are free text with many different values** (AC-7): the road class stays the only element with codes, and no hint suggests otherwise.

## D) Dependencies
- No new packages

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none. Signing keys and trust policy are made at test time
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
- **AC-2 to AC-4:** projection, selection, exact ends, connected networks, a border that separates them · listed in the spec
- **AC-13 to AC-16:** released engine on the command line and in the check runner · listed in the spec
- **AC-6:** INSPIRE GML that is valid against the published schemas · **not listed**, cheaper variant: a smaller set of object types without roads and E-roads
- **AC-19:** generated map · **not listed**, cheaper variant: a picture made once by hand

## H) Consequences
At the load from the spec (340 links, 300 nodes per country):
- **Memory:** unchanged
- **Response time:** a few seconds per assessment (limit: 30 s); measured in [qa-report.md](qa-report.md). The build gets longer by the assessments of the tests
- **Storage growth:** the repository grows by about 3 MB once; each dataset stays below 2 MB
- **Running cost:** none

## I) Shared code
**off-core `0.3.0`** (read from: installed package)
- **Reused:** reading and checking the profile (AC-10), verification and evaluation with a trust policy (AC-13), digests (AC-12)
- **Candidate to move:** none. Example data about roads belongs here

## Decision Log
- **Decision:** generated files and digests are written only by the generator, and a test compares them | **Simpler alternative:** write them once and keep them by hand | **Why not enough:** AC-1 and EC-4 ask for the same bytes again, and a digest by hand is easily forgotten (2027-01-01) → record docs/decisions/PROJ-9-examples-and-digests-only-from-the-generator.md
- **Decision:** crossings and border are fixed points in the code | **Simpler alternative:** compute them from the extracts at each run | **Why not enough:** they are agreed places; PROJ-11 publishes them as a list, and a change of the extracts must not move them (AC-4) (2027-01-01)
- **Decision:** two flat maps, one around each middle | **Simpler alternative:** add a fixed number of degrees | **Why not enough:** a degree of longitude is shorter further north, so shapes would be squeezed by 14 % (AC-2) (2027-01-01)
- **Decision:** the test for the check runner is a second case in the existing class | **Simpler alternative:** a class of its own | **Why not enough:** the CI job runs only the existing one, and the workflow must not change here (AC-16) (2027-01-01)

## Implementation
Built as designed. In detail:
- The road that ends too early is at crossing 4, the road with the class `99` at crossing 7. Around crossing 4 there are too few regional roads for a believable group of 24 sections.
- If one road has sections of different classes at a crossing, the whole road gets the more important class, so that no road changes its class just before the border.
- The bend at a crossing is at most 400 m long; the spec allows 500 m (EC-2).
- Auria has two E-roads with invented numbers, E997 and E998, which do not exist in the real network.
- Auria's ready-made description gives the hint `PATH_NEVER_FOUND` for properties that INSPIRE allows and the data does not use. This is the known behaviour of PROJ-23 and no gap.
- The index `artifacts/artifacts.json` and the folder with the artifacts are now also given to both services of the check runner test, so that the engine finds the core models (AC-16).
- The test of the README runs every shell block as written, except `./mvnw -B package`: it is the build that runs the test (AC-20).
- The test class of the decision evaluates the reports with a trust policy made in the test. Nothing of it is in the repository.
