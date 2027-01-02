# Briefing: OFF interoperability checks (`off-checks-interoperability`)

**Status:** basis of `/init`, 2027-01-01, with the decisions of its interview · **Scope:** the first version and where it leads; section 9 marks what has to be released by 8 and 11 January 2027 · **For:** [`off-engine`](https://github.com/open-fitness-framework/off-engine) (OFE) from 0.4.0, installed with [`off-deploy`](https://github.com/open-fitness-framework/off-deploy) · **Repository:** public under open-fitness-framework, Apache 2.0

## 1 Context

The INSPIRE Directive is being simplified. The compromise text of 14 December 2026 ([Council document 17183/26](https://data.consilium.europa.eu/doc/document/ST-17183-2026-INIT/en/pdf)) ends the detailed rules on data models and services. The goals stay. A new Article 7 asks Member States to make spatial data available in a way that enables combined and cross-border use. It is based on open, documented, vendor-neutral standards and names three means:

- (a) common coordinate reference systems, described in the metadata;
- (b) identifiers that refer to spatial objects unambiguously, with links to registers where relevant;
- (c) documentation of the key semantic elements.

Recital 8a adds that simplification should not reduce comparability, consistency or interoperability, and asks for a minimum level of interoperability. The text does not say how anyone would show that this level is reached. The Commission is to publish good practices.

This repository offers a first, testable answer: a small set of checks that work for any data model, and fitness profiles that use them: the **INSPIRE Seamless Use – Roads – Minimum Interoperability Profile** for one dataset, and a cross-border profile that tests whether two countries' networks really connect. Data providers can see how much is already done and which gaps remain, so that they can focus their effort. Others can argue about the criteria with something concrete in hand.

**What it is not:** the text was endorsed by the Member States' representatives on 11 December 2026, but Parliament and Council have not adopted it, and it may still change. The profile is a community proposal. Its thresholds are ours, not the legislator's. A decision of FIT does not mean that a dataset complies with the Directive.

## 2 Users

- **Data providers** who want to know whether others can use their data without asking them, and what to fix first.
- **National coordination bodies** that will have to say what acceptable implementation means.
- **Users who combine data** from several countries or authorities.
- **Authors of other profiles,** inside and outside INSPIRE, who reuse the checks with their own requirements.

## 3 Responsibilities

### 3.1 The main idea

**The profile asks for no particular data model.** A road network in the INSPIRE model and one in a national model are measured with the same checks and the same profile. What makes this possible is a small **core model** that is independent of the format, in the open standard [OGC Schemas](https://docs.ogc.org/is/23-058r2/23-058r2.html), and a description that comes with the data. For roads, the core model is derived from the INSPIRE specification: links, nodes, identifiers, geometry, connections and the road class. The profile names the core model with its digest, so nobody passes with a smaller one. Another theme gets the same profile with a core of its own.

- A dataset version consists of the data file and a **dataset description**: a small, documented JSON file. It names the coordinate reference system, says where each element of the core model is in the data, which national code stands for which shared one, and explains everything the core model does not cover.
- The checks read the description and compare it **with the data**. They never take its word for it: a property or code that occurs in the data but not in the description counts as undocumented.
- So no check needs names of properties as parameters. This matters, because OFF only accepts a result for a requirement if definition and parameters are identical. A parameter such as `roadClass` would tie the profile to one data model.

Later versions may also read explanations that already exist: GeoDCAT-AP, feature catalogues, GML schemas, the tables a GeoPackage has for this.

### 3.2 Checks for one dataset (version 0.1)

Each check has its own generic definition without any mention of INSPIRE. The ids in brackets are those of the concept (section 8).

| Check | Measures | Requirement in the profile | Article 7(1) |
|---|---|---|---|
| Identifier completeness (ID-01) | share of objects with an identifier | all | (b) |
| Identifier uniqueness (ID-02) | share of identifiers that occur once | all | (b) |
| Spatial reference (CRS-01, CRS-02) | the reference system is named in the description, and the data uses the same one | yes | (a) |
| Documented key elements (SEM-02) | share of key elements in the data that have a definition; numbers also need a unit or the statement that they have none. The share of all elements is measured too and shown in the same result | all key elements | (c) |
| Mandatory elements (new) | share of the mandatory values of the core model that the data has; the profile names the core model | all | combined use |
| Documented codes (SEM-03) | share of distinct codes in the data whose meaning is documented | all | (c) |

**Key elements** are object types and properties that are identifiers, geometry, relations between objects, codes or measured numbers. What the description does not mention counts as key too. Text and dates are never key. So a provider cannot make the task smaller by leaving something out.

### 3.3 Checks for two datasets together (version 0.2)

Two datasets can each be in good order and still not fit together at the border. So the data of both countries is assessed together: one dataset version that consists of both data files and both descriptions. The engine supports this today.

| Check | Measures | Requirement in the profile | Article 7(1) |
|---|---|---|---|
| Common reference system (CRS-03, COM-01) | share of geometries that can be brought into one common reference system | all | (a) |
| No clashing identifiers (COM-04) | share of identifiers that stay unique when both datasets are combined | all | (b) |
| Comparable classes (COM-03) | share of agreed border crossings where the road classes of both sides have a shared meaning; they may differ, because a class is a rank within one network | all | (c) |
| Connected crossings (COM-05, COM-06) | share of agreed border crossings where a road of each side ends within the tolerance of the other, and both belong to the main part of their network | all, tolerance 5 m | combined and cross-border use |

- **Agreed crossings:** a small published list of border points, named in the profile with its digest. So neither side decides alone what is counted.
- **Shared meaning:** each description says which shared class a national class corresponds to. The shared classes come from a public register, for roads the INSPIRE code list.
- **No preference for a model:** the checks treat both sides alike. A difference at a crossing is reported as a gap *between* the two, with the distance and both road ends, not as the error of one side.
- **Reference systems of version 0.2:** ETRS89 in degrees and ETRS89 / UTM zones 31 to 33. Others are reported as not assessable.

### 3.4 What a result says

- **What is there and what is missing:** every result gives the counts behind it, for example "9 of 10 crossings connected", and the evidence lists only the gaps: which object, which crossing, which code, how far off. So people see how much is done and where to put their effort.
- **Other limits for other purposes:** because the result is a measurement, another profile can set another limit for it.
- **Evidence** is free of values from the data and limited in size, as in `off-checks-inspire-tn`. The exception is an undocumented code: it is shown itself, with its property and the place of one example. For crossings it includes the positions from the agreed list, so that they can be shown on a map.
- **When a check cannot measure,** it says so and gives no value: an unreadable file, a missing description, no codes in the data. Each definition lists these cases.
- **Kinds of properties:** the description names the kind of each property, for example code, measurement or free text. Without a named kind a property counts as a key element. A property declared as free text that looks like codes is reported as a hint, so that nobody gains by a wrong label.

### 3.5 Formats

- GeoPackage for national data models and GML 3.2 for INSPIRE data. Two formats are needed to show that the profile does not depend on one.
- The reader for GML and the measuring of distances can be taken over from `off-checks-inspire-tn` (same licence, same organisation).
- **Later:** GeoJSON, GeoParquet.

### 3.6 Profiles

- **INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal):** the six requirements of 3.2, for one road dataset, each with the article it stands for.
- **Seamless Use – Cross-Border Roads:** the four requirements of 3.3, for two road networks and their agreed crossings.
- **Cross-Border Overview Map:** the same four measurements with more tolerant limits (at least 90 % of the crossings). It shows that one report can serve several purposes, and that data with gaps is already good enough for some of them.
- Every requirement has a source: the article, a good practice, or "proposed by this project". A public page explains the reasoning.

### 3.7 Example data

Two small road networks on either side of an invented border with ten agreed crossings, published as versioned files at public HTTPS addresses. The shapes of the roads come from open data (CC BY 4.0) of the Czech Republic and Austria, mirrored and moved into the open sea; everything else, including both gaps, is invented. The countries are called Auria and Borea. **Both have done good work, and each has one small gap left:**

| Dataset | Strength | Gap |
|---|---|---|
| Auria (country A), version 1: INSPIRE road network, GML, ETRS89 in degrees | fully harmonised; meets all six requirements on its own | at one crossing its road ends 15 m before the agreed point; this only shows together with the neighbour |
| Borea (country B), version 1: national road model, GeoPackage, ETRS89 / UTM 32 | complete identifiers, every property documented, exact at all ten crossings; five of six requirements | the meaning of road class `99` is not documented, and a road of this class crosses the border once |
| Auria, version 2 | the road end is corrected | – |
| Borea, version 2 | the same data; the description explains class `99` | – |

Expected results:

| Assessed | Result | Decision |
|---|---|---|
| A, version 1 | 6 of 6 requirements met | FIT |
| B, version 1 | 5 of 6 met; 4 of 5 codes documented | NOT_FIT, for one reason |
| A and B, version 1, cross-border roads | common reference system and identifiers complete; 9 of 10 crossings connected, 9 of 10 comparable | NOT_FIT, for two reasons at two crossings |
| the same report, overview map | every limit met | FIT |
| A and B, version 2, cross-border roads | 10 of 10 connected, 10 of 10 comparable | FIT |

For the tests there is one more dataset per check that breaks exactly one requirement.

## 4 Out of scope

- Legal compliance with INSPIRE or any other law
- Metadata search, downloads, services and licences (Articles 5, 11 and 11a): checks in the engine have no network access, so this needs a concept of its own
- Computing routes and comparing them with expected ones; connected crossings come first
- Correcting data, or saying which side has to correct it
- Judging whether a definition is *good*: the check sees that there is one
- Raster data
- Checks for one data model: those are in `off-checks-inspire-tn` and others

## 5 Constraints

- **OFF 0.3 core:** every requirement of a profile is mandatory, and "does not apply" is not a pass. So the first version has only requirements that make sense for every vector dataset. Links to registers, for example, have to wait or need a profile of their own.
- **Check pack:** a release follows the rules of `off-deploy` (`docs/check-packs.md`), so that `off-deploy pack install` works. It runs beside `off-checks-inspire-tn` and contains none of its checks.
- **Published documents never change:** a definition or profile keeps its content under its id and version in every catalogue. Start with 0.1 and expect new versions.
- **Patterns to follow:** `off-checks-inspire-tn` for structure, evidence, limits, tests against the released engine, and release.
- **Untrusted input:** data and descriptions come from strangers. Limits for size, depth and number of values; no network access.
- **Fair to everyone:** results show what is met before what is missing. No ranking of countries, data models or providers.
- **Words:** neutral and careful in public: "proposal", "minimum", never "compliant" or "official". No Commission or INSPIRE logos.
- **Operating mode for `/init`:** not a service.

## 6 Success criteria

- Every example dataset gets the expected results and decisions with the released engine and evaluator.
- **The same profile, unchanged, works for both data models.**
- The report on both countries, version 1, gives FIT for the overview map and NOT_FIT for cross-border roads.
- From the evidence alone, someone can name the two crossings and what to correct there.
- Someone outside the project can describe their own GeoPackage and get a result by following the README.
- `off-deploy pack install` installs the release beside the check pack for INSPIRE roads.
- A dataset of 1 million objects is checked within the engine's default limits (not needed for version 0.1).

## 7 Decisions of the `/init` interview (1 January 2027)

- **Name and place:** `off-checks-interoperability`, because the checks are generic. The profile for one dataset is called *INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)*; it applies to roads, because it names the road core model.
- **Built like** `off-checks-inspire-tn`: a Java plug-in, not a service.
- **Releases** go to GitHub Releases and Maven Central.
- **Which elements count:** key elements are required, all elements are measured (3.2).
- **Codes that are not marked** in the description count as key elements if their kind is not named. A property declared as free text that looks like codes gives a hint.
- **Tolerance at crossings:** 5 m, marked as our proposal; experts from road authorities should set it later.
- **Sign-off** of the profiles: the maintainer, with each release.

Still open: who would publish lists of agreed crossings in reality. It is a good question to raise with coordination bodies.

## 8 Source

The concept, with 27 requirements in three stages, was worked out with the help of an AI assistant in December 2026. Articles 5, 7, 11 and 11a and recitals 8, 8a and 24 were compared with the Council document on 1 January 2027 and match. Statements in it about other laws and about announcements of the Commission were not checked.

| Stage | Question | Here |
|---|---|---|
| 1 Prerequisites | Can this dataset be understood and processed on its own? | six checks in version 0.1, one more in 0.2 |
| 2 Access | Can someone else find and get it? | later |
| 3 Combination | Do two datasets work together for a purpose? | version 0.2, without routes |

## 9 Roadmap

| Order | Feature | Milestone |
|---|---|---|
| 1 | Platform: conventions check, CI | **0.1** |
| 2 | Dataset description: format, reader, limits | **0.1** |
| 3 | Reading objects, properties and reference system from GeoPackage and GML | **0.1** |
| 4 | Identifier completeness and uniqueness | **0.1** |
| 5 | Spatial reference | **0.1** |
| 6 | Documented elements and documented codes | **0.1** |
| 7 | Example data, profile for one dataset, test from data to decision | **0.1** |
| 8 | Release as a check pack | **0.1** |
| 9 | Two datasets in one assessment: reading both, common reference system, no clashing identifiers | **0.2** |
| 10 | Connected crossings | **0.2** |
| 11 | Comparable classes | **0.2** |
| 12 | Cross-border profiles, both versions of the example, test from data to decision | **0.2** |
| 13 | Readable schema; links to registers; more reference systems | B |
| 14 | Public page with the reasoning, and a way to comment | B |
| 15 | Routes across the border | B |
| 16 | Comparison of two versions, to show whether interoperability was lost | C |
| 17 | More formats and large datasets | C |
| 18 | Access: find, download, view | C |

**0.1:** released on Friday 8 January 2027. **0.2:** released on Monday 11 January 2027. **B:** first exchange with coordination bodies. **C:** later.

If time runs short, features drop in this order: 11, then the common reference system in 9 (both examples then use the same one). Connected crossings stay: they are the core of 0.2.
