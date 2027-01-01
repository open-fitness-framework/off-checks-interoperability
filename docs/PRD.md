# Product Requirements Document

> Decided with `/init` on 2027-01-01. Basis: `docs/briefing.md`.

## Vision

`off-checks-interoperability` is a check plug-in for the OFF Engine (OFE) that measures how well spatial data can be understood and combined, whatever its data model. It gives the goals of the revised INSPIRE Directive (Article 7 of the compromise text of 14 December 2026) a form that can be tested, and shows data providers how much is already done and which gaps remain.

It comes with fitness profiles that use the checks. The first is the *INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)*. The plug-in itself produces evidence and never decides fitness.

## Target group

- **Data providers** who want to know whether others can use their data without asking, and what to fix first.
- **National coordination bodies** that will have to say what acceptable implementation means.
- **Users who combine data** from several countries or authorities.
- **Profile authors,** inside and outside INSPIRE, who reuse the checks with their own limits.
- **Operators** who install the pack with `off-deploy` and need clear limits and an honest trust model.

## Core functions

Version 0.1 measures one dataset: complete and unique identifiers, a named and matching spatial reference, documentation of its elements and codes, and the mandatory elements of a core model, all compared with a description that comes with the data. The core model is independent of the format and written in an open standard (OGC Schemas), so a GML file and a GeoPackage can be measured against the same one. For roads it is derived from the INSPIRE specification. Version 0.2 assesses two road networks together: a common reference system, no clashing identifiers, comparable road classes and connected border crossings. Both come with example data and profiles that lead from the data to a decision.

**Key elements.** Documentation is measured twice, for key elements and for everything; the profile requires only the key elements. Key are identifiers, geometry, relations between objects, codes and measured numbers:
- the kind of a property follows from the core model or its explanation; what the description does not mention, or a number without a unit, counts as key;
- text and dates are never key; a text that looks like codes gives a hint;
- everything else counts only in the measurement of all elements.

## Success criteria

- Every example dataset gets the results and decisions named in the briefing (section 3.7) with the released OFE, the released off-core and the packs installed by `off-deploy`.
- The same profile, unchanged, works for an INSPIRE road network in GML and a national road model in GeoPackage.
- From the evidence alone, someone can name each gap: which property, which crossing, how far apart.
- One report on both networks gives FIT for the overview map and NOT_FIT for cross-border roads.
- Someone outside the project can describe their own GeoPackage and get a result by following the README.
- No check opens a network connection or starts a process.

## Constraints

- **Dates:** release 0.1 on 8 January 2027, release 0.2 on 11 January 2027. If time runs short, comparable classes are dropped first, then the transformation between reference systems. Connected crossings stay.
- **Language and build:** Java, minimum version 21, tested on 21 and 25; Maven via the Maven Wrapper (`docs/stack.md`).
- **OFE version:** built against and supported from OFE 0.4.0, the engine of `off-deploy` 0.1.0.
- **Delivery:** GitHub Releases as a check pack for `off-deploy`, and Maven Central (`org.open-fitness-framework:off-checks-interoperability`). Every release needs an approval on the GitHub environment `release`.
- **Public wording:** the Directive is not adopted yet. The profiles are proposals, their limits are ours, and FIT is not a statement of legal compliance. No Commission or INSPIRE logos.
- **Fairness:** results say what is met before what is missing. A gap at a crossing lies between two datasets; the checks never name a side at fault. No ranking of countries, data models or providers.
- **Sign-off:** Thorsten Reitz approves the content of every profile with its release. A published profile or definition never changes under its version.
- **License:** Apache 2.0.
- **Data protection:** the plug-in stores nothing outside the job. Evidence holds names of properties, positions, counts and distances, never values from the data. The only exception are codes: an undocumented code is shown itself (PROJ-8), and an error in a dataset description may show a code. GDPR applies to whoever runs the OFE.
- **Hosting:** none. The plug-in runs inside an OFE operated by someone else.
- **UI language(s):** none, the plug-in has no user interface. Definitions, evidence, Javadoc and README are in English.
- **Team and time:** one maintainer with the Software Factory; features go to the factory one at a time.

## Non-goals

- Legal compliance with INSPIRE or any other law.
- Access to data: discovery, downloads, services, licences. Checks have no network access.
- Judging whether a definition is good; the check sees that there is one.
- Computing routes, correcting data, or saying which side has to correct it.
- Raster data, and checks for one data model (those are in `off-checks-inspire-tn`).
- Deciding fitness or reading limits.
