# PROJ-2: CI (Maven, Java 21 and 25)

**Status:** Planned
**Type:** Platform
**Created:** 2027-01-01

## Dependencies
- PROJ-1 (Conventions check)

## Prerequisites (human)
- [ ] GitHub Actions is allowed in the repo, including reusable workflows from `thorsten-reitz/factory-pipelines` (Settings → Actions → General)
- [ ] Dependabot alerts and security updates are on (Settings → Code security)

## User Stories
- As the project owner I want every pull request to run all quality gates on Java 21 and 25 automatically so that I only merge tested changes.
- As the factory I want CI to run the same checks as `factory-verify` so that green locally and green in CI mean the same.
- As a maintainer I want dependency updates as pull requests so that vulnerable libraries are replaced quickly.

## Out of Scope
- Publishing, signing and the `release` environment (PROJ-10)
- Image, test environment, health endpoints, deploys: the plug-in is not a service
- The checks themselves (PROJ-3 onwards)
- Workflow logic of its own: it lives in factory-pipelines

## Acceptance Criteria
- [ ] AC-1: Given a pull request is opened or updated, or a push to `main` happens, when GitHub starts the workflows, then `.github/workflows/ci.yml` runs every check of `.factory/setup.json` on Java 21 and on Java 25 through `checks.yml` of factory-pipelines v0.5.0, and the run on this spec's PR is green on both.
- [ ] AC-2: Given a change that breaks formatting, introduces an Error Prone or NullAway finding, uses a network or process API in main code, or drops coverage below 90 % of lines or 85 % of branches, when CI runs, then it fails and the summary names the failing check. Each case is shown once with a temporary change whose run is linked in the QA report.
- [ ] AC-3: Given `.github/dependabot.yml`, then Dependabot opens weekly update PRs for Maven and GitHub Actions, grouped into one PR each, and never for the OFF artifacts and sqlite-jdbc, which move together by hand (`docs/stack.md`).
- [ ] AC-4: Given the same commit is built twice, when the two plug-in JARs are compared, then they are byte-identical.
- [ ] AC-5: Given `factory-verify` runs, then the checks `format`, `verify` and `workflows` are green.
- [ ] AC-6: Given the repo, then neither a workflow nor a test fixture contains a secret other than clearly marked test keys.
- [ ] AC-7: Given a push to `main`, when the workflow runs, then it builds and tests and publishes nothing. _(after merge)_

## Edge Cases
- EC-1: A check fails only on Java 25 → fix it so that both versions are green; never drop Java 25.
- EC-2: Maven Central limits the runner (HTTP 429) → Maven and the wrapper retry (`.mvn/maven.config`, `.mvn/wgetrc`).
- EC-3: actionlint reports a finding in a workflow rolled out by the organisation (`tf-*.yml`) → exclude exactly those files with a comment; findings in own workflows always fail.

## Technical Requirements (optional)
- `ci.yml` exists since `/init` and already runs on pull requests (deviation in `docs/operations.md` section 9). This feature proves it, adds Dependabot and the comparison of two builds, and changes the workflow only where a criterion needs it.

## Open Questions
- [ ] _none_

## Product Decisions
- Shared workflow of factory-pipelines instead of a project-owned one as in `off-checks-inspire-tn`: it exists since v0.4.0 and saves the scripts there (2027-01-01).
