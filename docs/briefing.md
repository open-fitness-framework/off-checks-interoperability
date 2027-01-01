# Briefing: OFF interoperability checks (`off-checks-interoperability`)

**Status:** draft for `/init`, 2027-01-01 · **Scope:** the first version and where it leads; section 9 marks what has to be released by 8 January 2027 · **For:** [`off-engine`](https://github.com/open-fitness-framework/off-engine) (OFE) from 0.4.0, installed with [`off-deploy`](https://github.com/open-fitness-framework/off-deploy) · **Repository:** public under open-fitness-framework, Apache 2.0

## 1 Context

The INSPIRE Directive is being simplified. The compromise text of 14 December 2026 ([Council document 17183/26](https://data.consilium.europa.eu/doc/document/ST-17183-2026-INIT/en/pdf)) ends the detailed rules on data models and services. The goals stay. A new Article 7 asks Member States to make spatial data available in a way that enables combined and cross-border use. It is based on open, documented, vendor-neutral standards and names three means:

- (a) common coordinate reference systems, described in the metadata;
- (b) identifiers that refer to spatial objects unambiguously, with links to registers where relevant;
- (c) documentation of the key semantic elements.

Recital 8a adds that simplification should not reduce comparability, consistency or interoperability, and asks for a minimum level of interoperability. The text does not say how anyone would show that this level is reached. The Commission is to publish good practices.

This repository offers a first, testable answer: a small set of checks that work for any data model, and a fitness profile that uses them, the **INSPIRE Seamless Use – Minimum Interoperability Profile**. Data providers can see where they stand, and others can argue about the criteria with something concrete in hand.

**What it is not:** the text was endorsed by the Member States' representatives on 11 December 2026, but Parliament and Council have not adopted it, and it may still change. The profile is a community proposal. Its thresholds are ours, not the legislator's. A decision of FIT does not mean that a dataset complies with the Directive.

## 2 Users

- **Data providers** who want to know whether others can use their data without asking them, and what to fix first.
- **National coordination bodies** that will have to say what acceptable implementation means.
- **Users who combine data** from several countries or authorities.
- **Authors of other profiles,** inside and outside INSPIRE, who reuse the checks with their own requirements.

## 3 Responsibilities

### 3.1 The main idea

**The profile says nothing about the data model.** A road network in the INSPIRE model and one in a national model are measured with the same checks and the same profile. What makes this possible is a description that comes with the data:

- A dataset version consists of the data file and a **dataset description**: a small, documented JSON file. It names the coordinate reference system, the object types, their properties with definition, value type and unit, which property identifies the objects, and the meaning of every code.
- The checks read the description and compare it **with the data**. They never take its word for it: a property or code that occurs in the data but not in the description counts as undocumented.
- So no check needs names of properties as parameters. This matters, because OFF only accepts a result for a requirement if definition and parameters are identical. A parameter such as `roadClass` would tie the profile to one data model.

The description is an interim format. Where possible, later versions read existing ones instead: GeoDCAT-AP, feature catalogues, GML schemas, the tables a GeoPackage has for this.

### 3.2 Checks of the first version

Each check has its own generic definition without any mention of INSPIRE. The ids in brackets are those of the concept (section 8).

| Check | Measures | Requirement in the profile | Article 7(1) |
|---|---|---|---|
| Identifier completeness (ID-01) | share of objects with an identifier | all | (b) |
| Identifier uniqueness (ID-02) | share of identifiers that occur once | all | (b) |
| Spatial reference (CRS-01, CRS-02) | the reference system is named in the description, and the data uses the same one | yes | (a) |
| Documented elements (SEM-02) | share of object types and properties in the data that have a definition; numbers also need a unit or the statement that they have none | all | (c) |
| Documented codes (SEM-03) | share of distinct codes in the data whose meaning is documented | all | (c) |

- **Details with every result:** the counts behind it, for codes also how many objects are affected. So another profile can set another limit for the same result.
- **Evidence:** a list of what is missing, without personal data and limited in size, as in `off-checks-inspire-tn`.
- **When a check cannot measure,** it says so and gives no value: an unreadable file, a missing description, no codes in the data. Each definition lists these cases.
- **Codes:** the description marks which properties hold codes. A text or whole-number property with few distinct values that is not marked is reported as a hint, so that nobody gains by not marking it.

### 3.3 Formats

- **First version:** GeoPackage for national data models and GML 3.2 for INSPIRE data. Two formats are needed to show that the profile does not depend on one.
- The reader for GML can be taken over from `off-checks-inspire-tn` (same licence, same organisation).
- **Later:** GeoJSON, GeoParquet.

### 3.4 Profiles

- **INSPIRE Seamless Use – Minimum Interoperability Profile, version 0.1:** the five requirements above, each with the article it stands for.
- **Overview map, version 0.1:** a second, more tolerant profile for the same checks. It accepts a few undocumented codes (at least 75 % documented). It shows that one report can serve several purposes.
- Every requirement has a source: the article, a good practice, or "proposed by this project". A public page explains the reasoning.

### 3.5 Example data

Two small synthetic road networks on either side of an invented border, made by a script in the repository and published as versioned files at public HTTPS addresses:

| Dataset | Model and format | Expected |
|---|---|---|
| Country A | INSPIRE road network, GML | meets both profiles |
| Country B, version 1 | national road model, GeoPackage; road class `99` has no documented meaning, so 4 of 5 codes are documented (0.8) | overview map: FIT; seamless use: NOT_FIT |
| Country B, version 2 | the same data, the description now explains `99` | meets both profiles |
| One more per check | breaks exactly one requirement | NOT_FIT for that reason |

## 4 Out of scope

- Legal compliance with INSPIRE or any other law
- Metadata search, downloads, services and licences (Articles 5, 11 and 11a): checks in the engine have no network access, so this needs a concept of its own
- Combining two datasets in one assessment (section 9, 9)
- Judging whether a definition is *good*: the check sees that there is one
- Raster data
- Checks for one data model: those are in `off-checks-inspire-tn` and others

## 5 Constraints

- **OFF 0.3 core:** every requirement of a profile is mandatory, and "does not apply" is not a pass. So the first version has only requirements that make sense for every vector dataset. Links to registers, for example, have to wait or need a profile of their own.
- **Check pack:** a release follows the rules of `off-deploy` (`docs/check-packs.md`), so that `off-deploy pack install` works. It runs beside `off-checks-inspire-tn` and contains none of its checks.
- **Published documents never change:** a definition or profile keeps its content under its id and version in every catalogue. Start with 0.1 and expect new versions.
- **Patterns to follow:** `off-checks-inspire-tn` for structure, evidence, limits, tests against the released engine, and release.
- **Untrusted input:** data and descriptions come from strangers. Limits for size, depth and number of values; no network access.
- **Words:** neutral and careful in public: "proposal", "minimum", never "compliant" or "official". No Commission or INSPIRE logos.
- **Operating mode for `/init`:** not a service.

## 6 Success criteria

- Every example dataset gets the expected results and decisions with the released engine and evaluator.
- **The same profile, unchanged, works for both data models.**
- The results of Country B, version 1 give FIT for one profile and NOT_FIT for the other, from one report.
- Someone outside the project can describe their own GeoPackage and get a result by following the README.
- `off-deploy pack install` installs the release beside the check pack for INSPIRE roads.
- A dataset of 1 million objects is checked within the engine's default limits (not needed for version 0.1).

## 7 Open questions for `/init`

- **Name and place:** *recommendation:* `off-checks-interoperability`, because the checks are generic; the INSPIRE profile is its first use.
- **Codes that are not marked** in the description: hint or failure. *Recommendation:* hint in 0.1, because guessing codes from values is never exact.
- **Which properties count:** all in the data, or only key ones. *Recommendation:* all in 0.1. It is simple, and providers cannot choose what is counted. Domain communities can define key elements later.
- **Who signs off the content** of the profile before its first release. *Recommendation:* the maintainers of OFF and one person with INSPIRE experience.
- **Name of the profile:** it contains "INSPIRE". *Recommendation:* keep it with "proposal" in the description, and check before publication whether that is acceptable to the Commission.

## 8 Source

The concept, with 27 requirements in three stages, was worked out with the help of an AI assistant in December 2026. Articles 5, 7, 11 and 11a and recitals 8, 8a and 24 were compared with the Council document on 1 January 2027 and match. Statements in it about other laws and about announcements of the Commission were not checked.

| Stage | Question | Here |
|---|---|---|
| 1 Prerequisites | Can this dataset be understood and processed on its own? | five of twelve requirements in version 0.1 |
| 2 Access | Can someone else find and get it? | later |
| 3 Combination | Do two datasets work together for a purpose? | later |

## 9 Roadmap

| Order | Feature | Milestone |
|---|---|---|
| 1 | Platform: conventions check, CI | **A** |
| 2 | Dataset description: format, reader, limits | **A** |
| 3 | Reading objects, properties and reference system from GeoPackage and GML | **A** |
| 4 | Identifier completeness and uniqueness | **A** |
| 5 | Spatial reference | **A** |
| 6 | Documented elements and documented codes | **A** |
| 7 | Example data, both profiles, test from data to decision | **A** |
| 8 | Release as a check pack | **A** |
| 9 | Two datasets together: a cross-border road network with crossing points, comparable classes and a route | B |
| 10 | Transformation into a common reference system; readable schema; links to registers | B |
| 11 | Public page with the reasoning, and a way to comment | B |
| 12 | Comparison of two versions, to show whether interoperability was lost | C |
| 13 | More formats and large datasets | C |
| 14 | Access: find, download, view | C |

**A:** released on Friday 8 January 2027. **B:** first exchange with coordination bodies. **C:** later. If time runs short, drop GML first and show Country A with the released INSPIRE checks instead.
