# QA Report: PROJ-10 Release as a Check Pack on GitHub and Maven Central (#37)

**Spec:** [spec.md](spec.md) · **Design:** [design.md](design.md)
**Tested on:** 2027-01-02 · **Commit:** `d507279`, afterwards only this report and one sentence in the runbook

## Result
**Production-ready:** Yes, after a rehearsal
- Acceptance criteria: 17 of 17 passed, as far as they can be tested before a release
- Bugs: Critical 0 · High 0 · Medium 0 · Low 0

**Not run here:** the workflow itself on GitHub, the check runner (no Docker in this environment; its two tests were skipped), and everything after the approval: signing with the release key, Maven Central, GitHub Release and attestations. The first two run in the dry run of the pull request, the rest in the rehearsal.

"Build stage" below means: the scripts of the component v0.5.0, run on this machine for version 0.1.0-rc.1 with a key made for the run.

## Acceptance Criteria
- ✅ AC-1: the build stage made JAR, sources, Javadoc, SBOM and POM, each signed with valid signatures; the component's check of the POM passed. The upload is open until the rehearsal.
- ✅ AC-2: the build stage made exactly the 11 files asked for, seven definitions among them, with `SHA256SUMS`. The JAR has the bytes of the one for Maven Central.
- ✅ AC-3: one top-level directory, 13 files, the bytes of the repository, no example data.
- ✅ AC-4: valid against the schema of off-deploy 0.1.0, also with an independent validator (`check-jsonschema`); content compared.
- ✅ AC-5: the workflow attests `SHA256SUMS` with a job of this repository, the component attests the others; the README shows both commands. Read, not run: an attestation first exists in the rehearsal.
- ✅ AC-6: 16 addresses for the four datasets; the build fails if a file is missing. The second sentence is checked after the release.
- ✅ AC-7: section made from the release files with both statements word for word; written again, it is replaced.
- ✅ AC-8: `scripts/release/prepare 0.1.0 --date 2027-01-08` changed version, date, changelog, README line and record, nothing else.
- ✅ AC-9: the gate command passed with the staged JAR and the unpacked archive; without one core model in the archive it fails. Tag rules come from the component. Check runner: only in CI.
- ✅ AC-10: only the component's publish stage, which waits for the approval, and the job after it can write; they use the files of the build stage. Read, not run.
- ✅ AC-11: descriptor and file names have the version 0.1.0-rc.1. Pre-release and the check by Maven Central are open until the rehearsal.
- ✅ AC-12: after a preparation, one changed byte in a core model made the build fail with "a change needs a new version"; the preparation refuses it too. Before, changes are free.
- ✅ AC-13: triggers, kept files and the missing path to the secrets read in the workflow. The pull request of this feature is the first dry run.
- ✅ AC-14: `release-config` is green, and red when one stage has another version; every other action is pinned by commit; secrets by name, only in the publish stage.
- ✅ AC-15: read; a test covers the 150 lines.
- ✅ AC-16: runbook, `docs/stack.md` and `docs/architecture.md` describe the release as built.
- ✅ AC-17: steps in the runbook. The orders it writes were run with the released OFE on the command line and the public files of `main`: Auria 1 gives six times 1, Borea 1 gives 0.8 for the codes and 1 for the others, as in PROJ-9. The steps on a stack are for the maintainer.

## Edge Cases
- ✅ EC-1, EC-2, EC-3, EC-5, EC-6: behaviour of the component, read in its code at v0.5.0; the runbook says what to do. Not run.
- ✅ EC-4: entries taken back, prepared again: the record is written anew. The date in the changelog then stays, which the runbook mentions.

## Measured Limits
- ✅ All files of a release: 440,151 bytes (limit 10 MB) · Method: sizes of the 11 files and `SHA256SUMS` from the build stage added up, one run

## Bugs
- None open. Found and corrected during the build: the reader of the table "Supported OFE versions" swallowed rows.

## Security
- No findings. Each job has only the rights it needs; before the approval no job can write to the repository; the build stage also gets an identity token, with which the component recognises its own version. Inputs reach shell commands only through environment variables. The dry run and the gate see no secret.

## Automated Tests
- Unit: 648 passed, 9 of them for the record · Integration: 70, of which 2 skipped (Docker) · Release scripts: 16 passed

## Screenshots
None, there is no user interface.
