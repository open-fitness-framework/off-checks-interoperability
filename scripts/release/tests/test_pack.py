"""Tests of scripts/release (PROJ-10). They work on copies of this repository's files in temporary folders
and use no network.

Run: python3 -m unittest discover -s scripts/release/tests -t scripts/release/tests
"""

from __future__ import annotations

import contextlib
import hashlib
import io
import json
import os
import re
import shutil
import subprocess
import sys
import tarfile
import tempfile
import unittest
import zipfile
from pathlib import Path

REPOSITORY = Path(__file__).resolve().parents[3]
sys.path.insert(0, str(REPOSITORY / "scripts/release"))

import pack  # noqa: E402

VERSION = "0.1.0-rc.1"
NAME = "off-checks-interoperability"
TOP = f"{NAME}-artifacts-{VERSION}"
COPIED = ("artifacts", "src/main/resources", "src/build", "scripts/release")
FILES = ("pom.xml", "README.md", "CHANGELOG.md", "NOTICE", "LICENSE")


class Case(unittest.TestCase):
    def setUp(self) -> None:
        folder = tempfile.TemporaryDirectory()
        self.addCleanup(folder.cleanup)
        self.root = Path(folder.name) / "copy"
        for name in COPIED:
            shutil.copytree(REPOSITORY / name, self.root / name, ignore=shutil.ignore_patterns("__pycache__"))
        for name in FILES:
            shutil.copyfile(REPOSITORY / name, self.root / name)
        # every test starts as before the first release, whatever has been recorded since
        self.write(pack.RECORD, '{"documents": []}')
        self.out = self.root / "out"

    def write(self, path: str, text: str) -> None:
        (self.root / path).write_text(text, encoding="utf-8")

    def read(self, path: str) -> str:
        return (self.root / path).read_text(encoding="utf-8")

    def build(self) -> list[str]:
        """Stands in for the build: a JAR with the definitions, and an SBOM."""
        (self.root / "target").mkdir(exist_ok=True)
        resources = self.root / "src/main/resources"
        with zipfile.ZipFile(self.root / f"target/{NAME}-{VERSION}.jar", "w") as jar:
            for path in resources.rglob("*.json"):
                jar.write(path, path.relative_to(resources).as_posix())
        self.write(f"target/{NAME}-{VERSION}-cyclonedx.json", "{}")
        with contextlib.redirect_stderr(io.StringIO()):
            return pack.assets(self.root, VERSION, self.out)


class AssetsTest(Case):
    def test_exactly_the_files_of_the_release(self) -> None:
        definitions = [p.name for p in (self.root / "src/main/resources/definitions").iterdir()]
        self.assertEqual(
            self.build(),
            sorted([*definitions, f"{NAME}-{VERSION}.jar", f"{NAME}-{VERSION}-cyclonedx.json", f"{TOP}.tar.gz", "off-deploy-pack.json"]),
        )
        for name in definitions:
            self.assertEqual((self.out / name).read_bytes(), (self.root / "src/main/resources/definitions" / name).read_bytes())

    def test_the_archive_has_everything_but_the_examples(self) -> None:
        self.build()
        source = self.root / "artifacts"
        expected = {
            f"{TOP}/{p.relative_to(source).as_posix()}": p.read_bytes()
            for p in source.rglob("*")
            if p.is_file() and p.relative_to(source).parts[0] != "examples"
        }
        expected |= {f"{TOP}/{name}": (self.root / name).read_bytes() for name in ("NOTICE", "LICENSE")}
        with tarfile.open(self.out / f"{TOP}.tar.gz") as tar:
            members = tar.getmembers()
            self.assertEqual({m.name: tar.extractfile(m).read() for m in members if m.isfile()}, expected)
        self.assertTrue(all(m.isfile() or m.isdir() for m in members))
        self.assertEqual({m.name.split("/")[0] for m in members}, {TOP})

    def test_the_same_input_gives_the_same_archive(self) -> None:
        self.build()
        first = (self.out / f"{TOP}.tar.gz").read_bytes()
        os.utime(self.root / "NOTICE", (1, 1))
        self.build()
        self.assertEqual((self.out / f"{TOP}.tar.gz").read_bytes(), first)

    def test_the_descriptor_names_files_that_exist(self) -> None:
        files = self.build()
        descriptor = json.loads((self.out / "off-deploy-pack.json").read_bytes())
        self.assertEqual(descriptor["name"], f"open-fitness-framework/{NAME}")
        self.assertEqual(descriptor["version"], VERSION)
        self.assertEqual(descriptor["minimumOfeVersion"], pack.pom_property(self.root, "off-engine.version"))
        for name in (descriptor["plugin"], descriptor["artifacts"], *descriptor["definitions"]):
            self.assertIn(name, files)
        published = {f"{TOP}/profiles/{p.name}" for p in (self.root / "artifacts/profiles").iterdir()}
        self.assertEqual(set(descriptor["profiles"]), published)
        with tarfile.open(self.out / descriptor["artifacts"]) as tar:
            self.assertLessEqual(published, set(tar.getnames()))

    def test_the_files_of_release_0_2(self) -> None:
        """PROJ-14 AC-17: eleven checks and definitions, three profiles, the list of crossings and its schema."""
        self.build()
        with zipfile.ZipFile(self.root / f"target/{NAME}-{VERSION}.jar") as jar:
            self.assertEqual(len(json.loads(jar.read(pack.MANIFEST))["checks"]), 11)
        descriptor = json.loads((self.out / "off-deploy-pack.json").read_bytes())
        self.assertEqual((len(descriptor["definitions"]), len(descriptor["profiles"])), (11, 3))
        with tarfile.open(self.out / f"{TOP}.tar.gz") as tar:
            self.assertLessEqual({f"{TOP}/crossings/auria-borea-0.1.json", f"{TOP}/schemas/crossings-0.1.json"}, set(tar.getnames()))

    def test_every_recorded_document_is_in_the_release(self) -> None:
        """PROJ-14 AC-18: what earlier releases published is in the files again, byte for byte."""
        self.build()
        digests = {hashlib.sha256(p.read_bytes()).hexdigest() for p in self.out.iterdir()}
        with tarfile.open(self.out / f"{TOP}.tar.gz") as tar:
            digests |= {hashlib.sha256(tar.extractfile(m).read()).hexdigest() for m in tar.getmembers() if m.isfile()}
        recorded = json.loads((REPOSITORY / pack.RECORD).read_bytes())["documents"]
        self.assertGreaterEqual(len(recorded), 11)
        self.assertEqual([d["id"] for d in recorded if d["sha256"] not in digests], [])

    def test_too_many_bytes_fail(self) -> None:
        self.write("artifacts/schemas/noise.bin", "")
        (self.root / "artifacts/schemas/noise.bin").write_bytes(os.urandom(pack.MAX_BYTES))
        with self.assertRaisesRegex(pack.Failure, "more than the limit"):
            self.build()

    def test_an_index_with_an_old_digest_fails(self) -> None:
        path = "artifacts/models/road-core/0.1/road-link.json"
        self.write(path, self.read(path) + "\n")
        with self.assertRaisesRegex(pack.Failure, "artifacts.json says"):
            self.build()


class SchemaTest(unittest.TestCase):
    SCHEMA = json.loads(pack.DESCRIPTOR_SCHEMA.read_bytes())
    VALID = {
        "formatVersion": 1, "name": "a/b", "version": "1.0.0", "minimumOfeVersion": "0.4.0",
        "artifacts": "a.tar.gz", "definitions": ["a.json"], "profiles": ["a/p.json"],
    }  # fmt: skip

    def test_valid(self) -> None:
        self.assertEqual(pack.schema_problems(self.VALID, self.SCHEMA), [])

    def test_every_rule(self) -> None:
        without = {k: v for k, v in self.VALID.items() if k != "artifacts"}
        cases = {
            "const": {"formatVersion": 2},
            "type": {"definitions": "a.json"},
            "pattern": {"version": "v1"},
            "maxLength": {"profiles": ["a" * 500 + ".json"]},
            "maxItems": {"definitions": [f"{i}.json" for i in range(201)]},
            "uniqueItems": {"definitions": ["a.json", "a.json"]},
            "additionalProperties": {"more": 1},
        }
        for rule, change in cases.items():
            with self.subTest(rule):
                problems = pack.schema_problems({**self.VALID, **change}, self.SCHEMA)
                self.assertTrue(any(p.endswith(rule) for p in problems), problems)
        self.assertIn("descriptor breaks the rule required", pack.schema_problems({}, self.SCHEMA))
        # profiles need an archive, and a pack needs a JAR or an archive
        self.assertEqual(len(pack.schema_problems(without, self.SCHEMA)), 2)

    def test_an_unknown_keyword_is_refused(self) -> None:
        with self.assertRaisesRegex(pack.Failure, "minLength"):
            pack.schema_problems("a", {"minLength": 2})


class NotesTest(Case):
    def test_documents_statements_and_addresses(self) -> None:
        self.build()
        section = pack.notes_section(self.root, VERSION, self.out)
        for statement in pack.STATEMENTS:
            self.assertIn(f"\n{statement}\n", section)
        self.assertIn("0.4.0 or later", section)
        rows = re.findall(r"^\| ([A-Z][a-z ]+) \| `(\S+)` \| (\S+) \| `([0-9a-f]{64})` \|$", section, re.M)
        frozen = pack.freezable(self.root)
        self.assertEqual(sorted(r[1:] for r in rows), sorted((d["id"], d["version"], d["sha256"]) for d in frozen))
        self.assertEqual({r[0] for r in rows}, {"Definition", "Profile", "Core model", "List of crossings", "Schema"})
        addresses = re.findall(r"^- (https://\S+)$", section, re.M)
        prefix = f"https://raw.githubusercontent.com/open-fitness-framework/{NAME}/v{VERSION}/"
        self.assertEqual(len(addresses), 16)
        for address in addresses:
            self.assertTrue((self.root / address.removeprefix(prefix)).is_file(), address)

    def test_written_again_it_is_replaced(self) -> None:
        old, new = (f"{pack.SECTION_START}\n{text}\n{pack.SECTION_END}\n" for text in ("old", "new"))
        once = pack.replace_section("Changes\n\n## Verify\n", old)
        self.assertEqual(once, f"Changes\n\n## Verify\n\n{old}")
        self.assertEqual(pack.replace_section(once, new), f"Changes\n\n## Verify\n\n{new}")


class PrepareTest(Case):
    """The command itself, with a stand-in for the component."""

    COMPONENT = (
        "import pathlib, sys\n"
        "root = pathlib.Path(sys.argv[2])\n"
        "if 'Unreleased' not in (root / 'CHANGELOG.md').read_text(): sys.exit('nothing to release')\n"
        "(root / 'component').write_text(' '.join(sys.argv[3:]))\n"
    )

    def setUp(self) -> None:
        super().setUp()
        subprocess.run(["git", "init", "-q", str(self.root)], check=True)
        (self.root / "java-release").mkdir()
        self.write("java-release/release.py", self.COMPONENT)
        self.write("CHANGELOG.md", "# Changelog\n\n## Supported OFE versions\n\n| a | b | c |\n|---|---|---|\n| 0.1.0 | 0.3.0 | 0.3.0 |\n\n## [Unreleased]\n")

    def prepare(self, *arguments: str) -> subprocess.CompletedProcess:
        environment = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}
        return subprocess.run(
            [str(self.root / "scripts/release/prepare"), *arguments],
            cwd=self.root,
            env={**environment, "RELEASE_COMPONENT_DIR": str(self.root)},
            capture_output=True,
            text=True,
        )

    def contents(self) -> dict[Path, str]:
        paths = [self.root / name for name in ("README.md", "CHANGELOG.md", "pom.xml", pack.RECORD)]
        paths += (self.root / "artifacts/examples/roads").rglob("*.*")
        return {path: hashlib.sha256(path.read_bytes()).hexdigest() for path in paths if path.is_file()}

    def test_versions_table_and_record(self) -> None:
        done = self.prepare("0.1.1", "--date", "2027-01-08")
        self.assertEqual(done.returncode, 0, done.stderr)
        self.assertEqual(self.read("component"), "prepare-version 0.1.1 --date 2027-01-08")
        readme = self.read("README.md")
        self.assertIn("**Status:** release 0.1.1", readme)
        self.assertIn("\nVERSION=0.1.1\n", readme)
        self.assertIn(f"off-deploy pack install {NAME}@0.1.1\n", readme)
        self.assertEqual(readme.count(f"{NAME}/v0.1.1/artifacts/examples/roads/"), 16)
        addresses = f"{NAME}/v0.1.1/artifacts/examples/roads/"
        examples = self.read("artifacts/examples/roads/README.md")
        self.assertEqual((examples.count(addresses), examples.count(f"{NAME}/v")), (16, 16))
        orders = list((self.root / "artifacts/examples/roads/orders").iterdir())
        self.assertEqual(len(orders), 4)
        for order in orders:
            self.assertEqual([f["url"].split(f"{NAME}/v")[1].split("/")[0] for f in json.loads(order.read_bytes())["snapshot"]["location"]["files"]], ["0.1.1"] * 8)
        self.assertNotIn("0.1.0", readme.replace("dataset-description/0.1", ""))
        self.assertIn("|---|---|---|\n| 0.1.1 | 0.4.0 | 0.4.0 |\n| 0.1.0 | 0.3.0 | 0.3.0 |\n\n", self.read("CHANGELOG.md"))
        documents = json.loads(self.read(pack.RECORD))["documents"]
        self.assertEqual(len(documents), 11 + 1 + 3 + 2 + 2)
        self.assertEqual({d["recordedBy"] for d in documents}, {"0.1.1"})

    def test_a_second_time_changes_nothing_more(self) -> None:
        self.assertEqual(self.prepare("0.1.0").returncode, 0)
        before = self.contents()
        self.assertEqual(self.prepare("0.1.0").returncode, 0)
        self.assertEqual(self.contents(), before)

    def test_later_only_new_documents_are_recorded(self) -> None:
        self.assertEqual(self.prepare("0.1.0").returncode, 0)
        self.write("artifacts/profiles/new.json", '{"id": "https://example.org/profiles/new/0.1", "version": "0.1"}')
        self.assertEqual(self.prepare("0.2.0").returncode, 0)
        documents = json.loads(self.read(pack.RECORD))["documents"]
        self.assertEqual([d["id"] for d in documents if d["recordedBy"] == "0.2.0"], ["https://example.org/profiles/new/0.1"])

    def test_a_problem_changes_nothing(self) -> None:
        self.assertEqual(self.prepare("0.1.0").returncode, 0)
        schema = "artifacts/schemas/dataset-description-0.1.json"
        original, before = self.read(schema), self.contents()
        for version in ("0.2", "v0.2.0", "0.2.0-rc.1"):
            self.assertIn("is not a release version", self.prepare(version).stderr)
        self.write(schema, original + "\n")
        self.assertIn("a change needs a new version", self.prepare("0.2.0").stderr)
        self.write(schema, original)
        self.assertEqual(self.contents(), before)
        order = "artifacts/examples/roads/orders/auria-1-borea-1.json"
        text = self.read(order)
        self.write(order, text.replace(f"{NAME}/v", f"{NAME}/"))
        self.assertIn("auria-1-borea-1.json has no place for the version", self.prepare("0.2.0").stderr)
        self.write(order, text)
        self.assertEqual(self.contents(), before)
        self.write("CHANGELOG.md", self.read("CHANGELOG.md").replace("Unreleased", "0.1.0"))
        before = self.contents()
        self.assertIn("nothing to release", self.prepare("0.2.0").stderr)
        self.assertEqual(self.contents(), before)


class ReadmeTest(Case):
    def test_it_shows_only_files_that_a_release_has(self) -> None:
        files = [*self.build(), "SHA256SUMS"]
        install = self.read("README.md").split("\n## Install\n")[1].split("\n## ")[0]
        shown = {name.replace("$VERSION", VERSION) for name in re.findall(rf"{NAME}[a-z-]*-\$VERSION[a-z.]+", install)}
        self.assertEqual(shown, {f"{NAME}-{VERSION}.jar", f"{TOP}.tar.gz"})
        self.assertLessEqual(shown, set(files))


if __name__ == "__main__":
    unittest.main()
