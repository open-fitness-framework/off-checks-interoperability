# Design: PROJ-2 CI (Maven, Java 21 and 25)

**Spec:** [spec.md](spec.md)

**Architecture impact:** none

## A) Components
```
.github/
+-- workflows/ci.yml               unchanged: calls checks.yml of factory-pipelines v0.5.0 for Java 21 and 25
+-- dependabot.yml                 new: weekly updates, one pull request for Maven, one for GitHub Actions
+-- scripts/check-reproducible     new: builds the commit twice and compares the JARs
.factory/setup.json                install step changed, check "reproducible" added
docs/stack.md                      section "Commands" follows
```

## B) Data Model
Nothing is stored. The result of a run is the table in its summary on GitHub: one row for the install step and one per check.

## C) Technical Decisions
- **The workflow stays as it is** (AC-1, AC-7): it already calls the shared workflow for both Java versions, on pull requests and on pushes to `main`. It has no step that publishes, and its token can only read the repository.
- **The install step no longer runs the quality gates** (AC-2): until now it built and installed the plug-in, which included formatting, Error Prone, forbidden APIs and Javadoc. A violation therefore failed as "Install", and no check was named. It now only validates the POM and loads what that needs. Every gate still runs, in the check `verify`.
- **Two builds are compared in a check of their own, `reproducible`** (AC-4): it exports the commit into two separate folders, builds both, one starting three seconds after the other, and compares the JARs byte by byte. Separate folders and start times reveal a path or a time that leaks into the JAR.
- **Dependabot** (AC-3): one group per ecosystem, major versions included, because the criterion asks for one pull request each. Left out are all artifacts of the OFF project, sqlite-jdbc, and the scripts of the Maven Wrapper, which `docs/stack.md` keeps at 3.3.4. Maven itself is updated.
- **Each failing case is shown on this pull request** (AC-2): one temporary commit per case, with its run linked in the QA report, and then a commit that takes them back.

## D) Dependencies
- No new packages

## E) Backend Needed?
No, the plug-in is not a service.

## F) Operations
- **New dependencies → health check:** none
- **New state → `state`:** none
- **New secrets (names only):** none
- **Feature flag:** none
- **Changed limits:** none

## G) Cost drivers
The spec has no list of accepted cost drivers.
- **AC-4:** two more builds in every run, for each Java version · **not listed**, cheaper variant: prove it once in the QA report, or only before a release (PROJ-10)
- **AC-2:** every failing case needs a CI run of its own · **not listed**, cheaper variant: show the cases on one machine only

## H) Consequences
The spec states no load; assumed: a few pull requests per day.
- **Memory:** unchanged
- **Response time:** a CI run takes a little longer because of `reproducible`; the QA report has the measured time
- **Storage growth:** none
- **Running cost:** none, GitHub Actions is free for public repositories

## I) Shared code
**off-core `0.3.0`** (version from `pom.xml`; its code was not read, because this feature has no Java code)
- **Reused:** nothing
- **Candidate to move:** none

## Decision Log
- **Decision:** the comparison runs as a permanent check | **Simpler alternative:** compare once and report it | **Why not enough:** the next change of the packaging (PROJ-3, PROJ-10) could break it unnoticed (2027-01-01)
- **Decision:** a small script | **Simpler alternative:** the compare goal of the Maven artifact plug-in | **Why not enough:** it builds twice in the same folder, so a leaked path stays hidden, and it changes the local Maven repository (2027-01-01)
- **Decision:** `install` validates only | **Simpler alternative:** keep it and accept "Install" as the name | **Why not enough:** AC-2 asks for the failing check by name (2027-01-01)
- **Decision:** temporary commits on this branch | **Simpler alternative:** faults on one machine only | **Why not enough:** AC-2 asks for a linked run per case (2027-01-01)

## Implementation
Built as planned. `ci.yml` did not have to change. One deviation: the temporary faults of AC-2 are seven instead of four, one for each kind of finding the criterion names. Their commits and the commit that removes them stay in the history of the branch.
