# QA Report: PROJ-1 Conventions Check (#5)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** `259246a`

## Result
**Production-ready:** Yes
- Acceptance criteria: 8 of 8 passed
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: section 3 says "none" with the reason and lists what exists at runtime: evidence, data in memory, the GeoPackage, the unpacked SQLite library. The main code writes no file and has no cache.
- ✅ AC-2: no network service at runtime. The main code has no network call; its only address is a documentation link in Javadoc. Addresses in data and descriptions are never opened (section 8).
- ✅ AC-3: briefing sections 5 and 6 and the PRD's constraints were compared line by line with section 8; six missing rows were added, the last one (licence, Apache 2.0) after the first acceptance (F-1). The plug-in JAR was opened and contains `META-INF/LICENSE`. Not operational, so without a row: dates, public wording, fairness, languages, team and time, the OFF 0.3 rules for profiles, and the template to follow. They stay in the PRD, the briefing and the design system.
- ✅ AC-4: no requirement contradicts "not a service" or section 9, so there was nothing to ask.
- ✅ AC-5: `format`, `verify` and `workflows` are green; the run on the final commit is in the pull request.
- ✅ AC-6: all sections are filled in; a search for template placeholders, italic hints and open markers finds nothing.
- ✅ AC-7: of the project's files only `docs/operations.md` changes. `design.md` and `qa-report.md` in the feature folder are the factory's own working documents.
- ✅ AC-8: section 12 has the date, the result and all six items.

## Edge Cases
- ✅ EC-1: the terms of the INSPIRE code list are not assumed. They are an open step in section 11, for PROJ-13 as the feature map says.
- ✅ EC-2: no secret value in the repository or its history (gitleaks).
- ✅ EC-3: section 12 says that there was no check code yet.
- ✅ EC-4: `docs/stack.md` and `.factory/setup.json` agree.

## Measured Limits
- No criterion states a limit.

## Bugs
- F-1 (low, from the acceptance): the licence requirement had no row in section 8. Fixed.
- No open bug. Two findings for PROJ-3 and PROJ-10 are in `docs/operations.md`, section 12.

## Security
- No findings. Only names of secrets are documented.

## Automated Tests
- Unit: the existing test is green · E2E: none. No test was added, because tests must not read `docs/` (CI skips documentation-only changes).

## Screenshots
None: no user interface.
