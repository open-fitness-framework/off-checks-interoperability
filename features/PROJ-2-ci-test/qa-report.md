# QA Report: PROJ-2 CI (Maven, Java 21 and 25) (#8)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-01 · **Commit:** `9ab3fce`

## Result
**Production-ready:** Yes
- Acceptance criteria: 6 of 6 passed; AC-7 can be seen only after the merge
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

## Acceptance Criteria
- ✅ AC-1: `ci.yml` starts on pull requests and on pushes to `main` and calls `checks.yml` of factory-pipelines v0.5.0. [Run 53161897142](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53161897142) on this pull request ran all four checks of `.factory/setup.json` and is green on Java 21 and 25.
- ✅ AC-2: each case failed CI on both Java versions, for the intended reason:

  | Temporary change | Check that failed | Message | Run |
  |---|---|---|---|
  | Wrong indentation | `format` and `verify` | format violations | [53162075133](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162075133) |
  | Exception created, not thrown | `verify` and `reproducible` | Error Prone `DeadException` | [53162240286](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162240286) |
  | `null` returned where not allowed | `verify` and `reproducible` | `NullAway` | [53162351046](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162351046) |
  | `java.net.URI` in main code | `verify` | Checks must not use the network | [53162470989](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162470989) |
  | `ProcessBuilder` in main code | `verify` | Checks must not start processes | [53162600262](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162600262) |
  | Untested method | `verify` | lines covered 0.00, minimum 0.90 | [53162750194](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162750194) |
  | Half-tested condition | `verify` | branches covered 0.50, minimum 0.85 | [53162875443](https://github.com/open-fitness-framework/off-checks-interoperability/actions/runs/53162875443) |

  `reproducible` is red as well when the code does not compile, because it builds too. The check that failed was read from the log of each run. The summary page cannot be read through the API, so its table was produced with the scripts of factory-pipelines v0.5.0 for the network case: the row "Check `verify`" is the failed one, and "Install" is green.
- ✅ AC-3: `.github/dependabot.yml` is valid against Dependabot's schema: weekly, one group each for Maven and GitHub Actions, OFF artifacts and sqlite-jdbc ignored. The first real pull requests come after the merge.
- ✅ AC-4: the check `reproducible` builds the commit in two folders, and the JARs are byte-identical on Java 21 and on Java 25. Counter-test: with the build time written into the manifest the check fails.
- ✅ AC-5: `format`, `verify`, `workflows` and the new `reproducible` are green; the run on the final commit is in the pull request.
- ✅ AC-6: the workflow uses no secret, the repository has no test fixtures, and gitleaks finds nothing in the whole history.
- ⏳ AC-7 _(after merge)_: the workflow has no step that publishes and can only read the repository. To be seen in the first run on `main`.

## Edge Cases
- ✅ EC-1: no check fails on only one Java version; both stay in the matrix.
- ✅ EC-2: a local server answered selected requests with 429. Maven and the download with `.mvn/wgetrc` both tried again and succeeded.
- ✅ EC-3: there is no `tf-*.yml` in the repository, so nothing is excluded. `actionlint` checks every workflow.

## Measured Limits
- No criterion states a limit. For information: `reproducible` took 7 s (Java 21) and 10 s (Java 25) in one CI run; the whole job took less than a minute.

## Bugs
- None open. Before this feature a forbidden API, a format violation or a compiler finding failed in the install step, and the summary named no check. Fixed by the new install command.

## Security
- No findings. The workflow is unchanged: read access only, and an identity token that factory-pipelines uses to find its own version.

## Automated Tests
- Unit: the existing test is green. The gates are tested by the seven runs above. E2E: none.

## Notes
- JARs built on Java 21 and on Java 25 differ from each other. Only builds with the same Java version are compared.
- Dependabot opens no security pull requests for the ignored dependencies, only alerts.

## Screenshots
None: no user interface.
