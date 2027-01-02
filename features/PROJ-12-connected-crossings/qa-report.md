# QA Report: PROJ-12 Connected Crossings (#48)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-02 · **Commit:** `5ceec46`

## Result
**Production-ready:** Yes
- Acceptance criteria: 19 of 19 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0 open

## Acceptance Criteria
- ✅ AC-1: format with its further members; ids of 1 to 50 characters, unique; titles optional. The list is plain GeoJSON with longitude first (`CrossingListTest`). Not opened in a GIS program here
- ✅ AC-2: schema, the list with the ten crossings of `Border`, entry in the index; the generator writes the same bytes again (`CrossingListTest`, `RoadExamplesTest`)
- ✅ AC-3: each mistake gives `CROSSINGS_UNUSABLE` with what is wrong and where; 1,000 crossings and 1 MiB are still allowed (`CrossingListTest`)
- ✅ AC-4: exactly the four parameters; a radius smaller than the tolerance gives `PARAMETERS_INVALID`
- ✅ AC-5: line and nodes are found by their roles; a model without them gives `MODEL_UNUSABLE`
- ✅ AC-6: none, one or three networks: `inapplicable`, `TWO_NETWORKS_NEEDED`
- ✅ AC-7: links are connected by the names of their nodes, in GML and GeoPackage; of equal parts the one with the first link is the main network
- ✅ AC-8: an end belongs to the nearest crossing within the radius
- ✅ AC-9: the distance between the two ends decides, not that to the agreed point
- ✅ AC-10: value and both numbers
- ✅ AC-11: one gap for each crossing with the first code that applies and what it names
- ✅ AC-12: both networks alike, in the order of their folders; no coordinate of the data in evidence, report or output of the released engine (`CrossingsCommandLineIT`)
- ✅ AC-13: hints `SEPARATE_PARTS` and `LINE_WITHOUT_ENDS` with their numbers, value unchanged
- ✅ AC-14: `REFERENCE_SYSTEM_NOT_SUPPORTED`, with systems and numbers
- ✅ AC-15: versions 1: 0.9, one gap `TOO_FAR_APART` at crossing 4 with 14.99 m; versions 2: 1, no gap. Also with the packaged JAR through the engine (`ExampleCrossingsTest`, `TwoCountriesIT`)
- ✅ AC-16: the other order of folders changes only the order of the sides
- ✅ AC-17: all four variants give exactly the expected result (`ExampleCrossingsTest`)
- ✅ AC-18: of two roads on each side the nearest pair on the main networks counts
- ✅ AC-19: see "Measured Limits"

Where no test is named, it is `ConnectedCrossingsCheckTest`.

## Edge Cases
- ✅ EC-1: a link without one node is connected through the other
- ✅ EC-2: of both ends of a link the nearer to the crossing counts
- ✅ EC-3: a distance equal to the tolerance is connected
- ✅ EC-4: several object types with the model are one network
- ✅ EC-5: a network without links: `ROAD_MISSING` everywhere
- ✅ EC-6: two crossings at the same position: the first of the list gets the ends
- ✅ EC-7: WGS 84 and ETRS89 are treated as the same; the definition says so

## Measured Limits
- ✅ AC-19: 7.7, 8.6, 7.4 s, median 7.7 s (limit 120 s) · two networks with 100,000 links each and 1,000 crossings, made in `CrossingsSizeTest`. Each run in a Java process of its own with `-Xmx256m`, time around the check, 3 runs. Measured in the job container with 4 cores, not on the CI runner; the same test runs there on every change

## Bugs
None open. Found and corrected while testing:
- Names of nodes that are reached through a linked object were lost, because a list was emptied too early.
- The notes of a release did not name lists of crossings as their own kind.

One test changed its rule: the search for names of data models in definitions now leaves out the code `ROAD_MISSING`, whose name AC-11 fixes.

## Security
- **Values from the data:** a marker in names of nodes and other columns, made-up node numbers and all coordinates with seven decimals were searched for in evidence, report and output of the released engine. Only positions of the public list appear.
- **Hostile lists:** at most 1 MiB and 1,000 crossings, strict JSON; titles never get into the evidence.
- **Many ends at one crossing:** data made on purpose, with tens of thousands of ends at one crossing on the same latitude, can make the comparison slow. It can be interrupted, and the time limit of the engine ends it.
- **Network and processes:** none, checked in the build.

## Automated Tests
- Unit: 777 green · Integration with packaged JAR and released engine: 72 green, 2 skipped (`CheckRunnerIT` needs Docker, runs in its own CI job) · Release scripts: 16 green

## Screenshots
None, there is no user interface.
