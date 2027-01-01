# Project Map

This project runs through the **Software Factory**. off-checks-interoperability is a Java check plug-in for the OFF Engine (OFE) that measures the interoperability of spatial data in any data model, and the home of the proposed INSPIRE Seamless Use profiles. It is delivered as a check pack (GitHub Releases, Maven Central) and is not deployed from this repo.

## Workflow
1. `/init`: once at the start (done). Briefing → vision (`docs/PRD.md`), stack (`docs/stack.md`), style guide (`docs/design-system.md`), operations (`docs/operations.md`), feature map (`features/INDEX.md`), skeleton.
2. `/write-spec PROJ-X`: write the spec for a feature in an interview → `features/PROJ-X-name/spec.md`. The spec is the contract.
3. `/to-factory PROJ-X`: hand over to the factory. The factory builds, tests and opens a pull request. One feature at a time.
4. Review and merge the pull request.

## Git workflow
- Every change goes through a pull request: create a branch, commit, push the branch, `gh pr create`. Never push to `main`, not even for docs, spec fixes or one-line changes, and not right after `/init`.
- Some accounts can bypass the branch rulesets. Never rely on that. If push output shows "Bypassed rule violations", stop and tell the maintainer. Don't trim push output.
- Ask before pushing a branch.
- The maintainer merges pull requests. Never run `gh pr merge`, never use `--admin` or `--auto`. Open the pull request, report the checks, and continue once it is merged.
- Rebase merges only. When a branch conflicts with `main`, rebase it onto current `main` and force-push the branch, after asking. Don't merge `main` into it.
- Branch names: `type/short-topic`, e.g. `docs/proj-4-prerequisite`. Commits: `type(PROJ-X): description`, in English.
- The factory reads specs from `main`. A spec change, such as ticking prerequisites, must be merged through its pull request before `/to-factory`.
- Rulesets named `[tf] …` are rolled out by the organisation and overwritten every day. Never edit them; extra rules go into a separate repository ruleset.

## Where things are
- `docs/briefing.md`: starting point, scope and example data
- `docs/PRD.md`: vision, goals, constraints
- `docs/stack.md`: technical decisions and conventions (binding for the factory)
- `docs/design-system.md`: definitions, evidence, dataset description, profiles, words
- `docs/operations.md`: not a service; secrets for releases, requirements, deviations
- `docs/architecture.md`: building blocks and interfaces
- `features/`: feature map and per feature `spec.md` (you), `design.md` + `qa-report.md` (factory)
- `.factory/setup.json`: how to install and check; `.factory/Dockerfile`: adds the JDK to the factory job image
- Template for OFE check plug-ins: https://github.com/open-fitness-framework/off-checks-inspire-tn

## Rules
- Spec first, then implementation. No feature without `spec.md`.
- `./mvnw -B verify` must be green.
- Checks know no data model: no feature type, property, code or theme in main code or definitions.
- Checks measure and never decide fitness. They use no network and start no processes.
- The dataset description is compared with the data, never trusted.
- Show what is met before what is missing. A gap between two datasets names no side at fault.
- No values from the data in evidence, messages or test output. Exceptions: evidence shows codes in use that are not explained, at most 50 characters, only through `ShownCode`; errors in a dataset description may show a code written there.
- Published definitions, profiles and lists never change under their version.
- Public wording: proposal, minimum; never official, compliant or standard.
