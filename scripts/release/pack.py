#!/usr/bin/env python3
"""What a release of this check pack adds to the release component of factory-pipelines (PROJ-10).

The component builds, tests, signs, publishes and creates the GitHub Release. This script does what is
special about this repository:

  prepare-check VERSION          before the component's preparation: our part of it can run
  prepare-finish VERSION         after it: README, addresses of the examples, table of OFE versions, record
  assets VERSION OUT             the files of the GitHub Release, except SHA256SUMS
  notes-section VERSION FILES    our section of the release notes, on standard output
  replace-section BODY SECTION   the release notes with exactly one such section, on standard output

Python standard library only. Messages go to standard error; a failure ends with exit code 1.
Taken over from off-checks-inspire-tn and adapted, see NOTICE.
"""

from __future__ import annotations

import argparse
import datetime
import gzip
import hashlib
import io
import json
import os
import re
import shutil
import sys
import tarfile
import zipfile
from pathlib import Path

NAME = "off-checks-interoperability"
REPOSITORY = f"open-fitness-framework/{NAME}"
MANIFEST = "META-INF/ofe/plugin-manifest.json"
RECORD = "src/build/recorded-documents.json"
DESCRIPTOR = "off-deploy-pack.json"
DESCRIPTOR_SCHEMA = Path(__file__).with_name("off-deploy-pack-1.schema.json")
# Published folders of artifacts/ that artifacts.json does not name. The examples stay outside.
MORE_FOLDERS = ("codelists", "descriptions", "schemas")
EXAMPLES = "artifacts/examples/roads"
ORDERS = f"{EXAMPLES}/orders"
# All files of a release together (PROJ-10, "Load and limits")
MAX_BYTES = 10_000_000

NUMBER = r"(?:0|[1-9][0-9]*)"
RELEASE = re.compile(rf"{NUMBER}\.{NUMBER}\.{NUMBER}")
ANY_VERSION = r"[0-9][0-9A-Za-z.-]*"
RAW = f"https://raw.githubusercontent.com/{REPOSITORY}/v"
# The addresses of the example files at the tag: in both READMEs and in the orders (PROJ-14)
ADDRESS = (re.compile(re.escape(RAW) + ANY_VERSION + "/"), RAW + "{version}/")
# The lines and places of the README that name a version
README_PLACES = (
    (re.compile(r"^\*\*Status:\*\* .*$", re.M), "**Status:** release {version}, see the [changelog](CHANGELOG.md)."),
    (re.compile(r"^VERSION=\S*$", re.M), "VERSION={version}"),
    (re.compile(re.escape(NAME) + "@" + ANY_VERSION), NAME + "@{version}"),
    ADDRESS,
)
OFE_TABLE = re.compile(r"(^## Supported OFE versions\n\n\|[^\n]*\n\|[-| ]+\|\n)((?:\|[^\n]*\n)*)", re.M)
SECTION_START = f"<!-- {NAME}:details:start -->"
SECTION_END = f"<!-- {NAME}:details:end -->"
STATEMENTS = (
    "The profiles in this release were approved by the maintainer. They are proposals of this project, "
    "not official INSPIRE requirements, and FIT is no statement of legal compliance.",
    "The Directive they refer to is not adopted yet.",
)


class Failure(Exception):
    """A step failed; the message says what to do."""


def info(message: str) -> None:
    print(message, file=sys.stderr)


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def pom_property(root: Path, name: str) -> str:
    match = re.search(rf"<{re.escape(name)}>([^<]+)</", (root / "pom.xml").read_text(encoding="utf-8"))
    if match is None:
        raise Failure(f"pom.xml: no property <{name}>")
    return match.group(1).strip()


def minimum_ofe(root: Path) -> str:
    """The lowest supported OFE version is the one we build against (docs/stack.md)."""
    version = pom_property(root, "off-engine.version")
    if not RELEASE.fullmatch(version):
        raise Failure(f"pom.xml: off-engine.version is {version}, not a released version X.Y.Z")
    return version


# --- Files of the GitHub Release -------------------------------------------------------------------


def top_folder(version: str) -> str:
    return f"{NAME}-artifacts-{version}"


def indexed(root: Path) -> list[str]:
    """The paths that artifacts/artifacts.json names, each with the digest the file really has."""
    paths = []
    for entry in json.loads((root / "artifacts/artifacts.json").read_bytes())["artifacts"]:
        actual = sha256((root / "artifacts" / entry["path"]).read_bytes())
        if actual != entry["digest"]["value"]:
            raise Failure(f"artifacts/{entry['path']}: SHA-256 is {actual}, artifacts.json says {entry['digest']['value']}")
        paths.append(entry["path"])
    return paths


def packed_paths(root: Path) -> list[str]:
    """The files of artifacts/ that go into the archive, relative to artifacts/."""
    source = root / "artifacts"
    paths = {"artifacts.json", *indexed(root)}
    for folder in MORE_FOLDERS:
        paths.update(p.relative_to(source).as_posix() for p in (source / folder).rglob("*") if p.is_file())
    return sorted(paths)


def write_archive(root: Path, version: str, target: Path) -> None:
    """One top-level folder with the packed files, NOTICE and LICENSE; same input, same bytes."""
    stamp = datetime.datetime.fromisoformat(pom_property(root, "project.build.outputTimestamp").replace("Z", "+00:00"))
    files = {path: root / "artifacts" / path for path in packed_paths(root)}
    files |= {name: root / name for name in ("LICENSE", "NOTICE")}
    folders = {parent.as_posix() for path in files for parent in Path(path).parents if parent.as_posix() != "."}
    buffer = io.BytesIO()
    with tarfile.open(fileobj=buffer, mode="w", format=tarfile.PAX_FORMAT) as tar:
        for path in ["", *sorted(folders | files.keys())]:
            entry = tarfile.TarInfo(f"{top_folder(version)}/{path}".rstrip("/"))
            entry.mtime = int(stamp.timestamp())
            if path in files:
                data = files[path].read_bytes()
                entry.size = len(data)
                entry.mode = 0o644
                tar.addfile(entry, io.BytesIO(data))
            else:
                entry.type = tarfile.DIRTYPE
                entry.mode = 0o755
                tar.addfile(entry)
    with open(target, "wb") as raw, gzip.GzipFile(filename="", mode="wb", fileobj=raw, mtime=0) as packed:
        packed.write(buffer.getvalue())


def jar_definitions(jar: Path) -> dict[str, bytes]:
    """The definition documents of the JAR by file name, as its plug-in manifest names them."""
    with zipfile.ZipFile(jar) as archive:
        checks = json.loads(archive.read(MANIFEST))["checks"]
        paths = [definition["path"] for check in checks for definition in check["definitions"]]
        return {path.rsplit("/", 1)[-1]: archive.read(path) for path in paths}


def descriptor(root: Path, version: str, definitions: list[str]) -> dict:
    """What off-deploy reads to install the pack."""
    profiles = [
        path
        for path in indexed(root)
        if json.loads((root / "artifacts" / path).read_bytes()).get("type") == "FitnessProfile"
    ]
    result = {
        "formatVersion": 1,
        "name": REPOSITORY,
        "version": version,
        "minimumOfeVersion": minimum_ofe(root),
        "plugin": f"{NAME}-{version}.jar",
        "artifacts": f"{top_folder(version)}.tar.gz",
        "definitions": sorted(definitions),
        "profiles": [f"{top_folder(version)}/{path}" for path in profiles],
    }
    problems = schema_problems(result, json.loads(DESCRIPTOR_SCHEMA.read_bytes()))
    if problems:
        raise Failure(f"{DESCRIPTOR} is not valid: " + "; ".join(problems))
    return result


def assets(root: Path, version: str, out: Path) -> list[str]:
    out.mkdir(parents=True, exist_ok=True)
    jar = root / "target" / f"{NAME}-{version}.jar"
    sbom = root / "target" / f"{NAME}-{version}-cyclonedx.json"
    for path in (jar, sbom):
        if not path.is_file():
            raise Failure(f"target/{path.name} is missing; the component's stage for Maven Central writes it")
        shutil.copyfile(path, out / path.name)
    definitions = jar_definitions(jar)
    for name, data in definitions.items():
        (out / name).write_bytes(data)
    write_archive(root, version, out / f"{top_folder(version)}.tar.gz")
    text = json.dumps(descriptor(root, version, list(definitions)), indent=2) + "\n"
    (out / DESCRIPTOR).write_text(text, encoding="utf-8", newline="\n")
    files = sorted(out.iterdir())
    # SHA256SUMS comes later: one line per file with digest, two spaces, name and line end
    size = sum(f.stat().st_size + 64 + 2 + len(f.name) + 1 for f in files)
    if size > MAX_BYTES:
        raise Failure(f"the files of the release have {size} bytes, more than the limit of {MAX_BYTES}")
    info(f"{len(files)} files, {size} bytes with SHA256SUMS: " + ", ".join(f.name for f in files))
    return [f.name for f in files]


# --- The schema of the descriptor ------------------------------------------------------------------

TYPES = {"object": dict, "array": list, "string": str}
ANNOTATIONS = {"$schema", "$id", "title", "description"}


def schema_problems(value: object, schema: dict, where: str = "descriptor") -> list[str]:
    """Checks the part of JSON Schema that the schema of off-deploy uses; refuses any other keyword."""
    problems: list[str] = []
    for keyword, rule in schema.items():
        ok = True
        if keyword in ANNOTATIONS:
            continue
        if keyword == "type":
            ok = isinstance(value, TYPES[rule])
        elif keyword == "const":
            ok = value == rule and type(value) is type(rule)
        elif keyword == "pattern":
            ok = not isinstance(value, str) or re.search(rule, value) is not None
        elif keyword == "maxLength":
            ok = not isinstance(value, str) or len(value) <= rule
        elif keyword == "maxItems":
            ok = not isinstance(value, list) or len(value) <= rule
        elif keyword == "uniqueItems":
            ok = not rule or not isinstance(value, list) or len({json.dumps(v) for v in value}) == len(value)
        elif keyword == "required":
            ok = not isinstance(value, dict) or all(name in value for name in rule)
        elif keyword == "additionalProperties":
            if rule is not False:
                raise Failure("the schema of the descriptor uses additionalProperties in an unknown way")
            ok = not isinstance(value, dict) or all(name in schema.get("properties", {}) for name in value)
        elif keyword == "anyOf":
            ok = any(not schema_problems(value, option, where) for option in rule)
        elif keyword == "items":
            for index, item in enumerate(value if isinstance(value, list) else []):
                problems += schema_problems(item, rule, f"{where}[{index}]")
        elif keyword in ("properties", "dependentSchemas"):
            for name, part in rule.items() if isinstance(value, dict) else ():
                if name in value:
                    target, place = (value[name], f"{where}.{name}") if keyword == "properties" else (value, where)
                    problems += schema_problems(target, part, place)
        else:
            raise Failure(f"the schema of the descriptor uses {keyword}, which this script does not know")
        if not ok:
            problems.append(f"{where} breaks the rule {keyword}")
    return problems


# --- Documents that never change once recorded -----------------------------------------------------


def document_key(document: dict) -> tuple[str, str]:
    """Id and version. Models and schemas have their version only in the id."""
    identifier = document.get("id") or document.get("$id")
    if not isinstance(identifier, str):
        raise Failure("a definition, profile, model or schema has no id")
    version = document.get("version")
    if version is None:
        match = re.search(r"/([0-9]+\.[0-9]+)(?:/|$)", identifier)
        if match is None:
            raise Failure(f"{identifier}: no version, neither as a member nor in the id")
        version = match.group(1)
    return identifier, version


def freezable(root: Path) -> list[dict]:
    """Every definition, list of crossings, profile, core model and schema. RecordedDocuments.java knows the same folders."""
    found = []
    for folder in ("src/main/resources/definitions", "artifacts/crossings", "artifacts/profiles", "artifacts/models", "artifacts/schemas"):
        for path in sorted((root / folder).rglob("*.json")):
            data = path.read_bytes()
            identifier, version = document_key(json.loads(data))
            found.append({"id": identifier, "version": version, "sha256": sha256(data)})
    return found


def read_record(root: Path) -> list[dict]:
    try:
        return json.loads((root / RECORD).read_bytes())["documents"]
    except (OSError, ValueError, KeyError, TypeError) as error:
        raise Failure(f"{RECORD} is not readable: {error}") from error


def merged_record(root: Path, version: str) -> list[dict]:
    """The record with everything that is new. Fails if something recorded has other bytes now."""
    record = read_record(root)
    known = {(entry["id"], entry["version"]): entry for entry in record}
    for document in freezable(root):
        entry = known.get((document["id"], document["version"]))
        if entry is None:
            record.append({**document, "recordedBy": version})
        elif entry["sha256"] != document["sha256"]:
            raise Failure(
                f"{document['id']} was recorded for release {entry['recordedBy']} and has changed since; "
                "a change needs a new version"
            )
    return sorted(record, key=lambda entry: (entry["id"], entry["version"]))


# --- Preparation -----------------------------------------------------------------------------------


def with_version(path: Path, version: str, places: tuple = README_PLACES) -> str:
    content = path.read_text(encoding="utf-8")
    for pattern, text in places:
        content, count = pattern.subn(text.format(version=version), content)
        if count == 0:
            raise Failure(f"{path.name} has no place for the version: {text}")
    return content


def with_ofe_row(changelog: str, version: str, ofe: str) -> str:
    """The table with one row for the version, above the older ones."""
    table = OFE_TABLE.search(changelog)
    if table is None:
        raise Failure('CHANGELOG.md has no table under "## Supported OFE versions"')
    older = [row for row in table.group(2).splitlines(True) if row.split("|")[1].strip() != version]
    row = f"| {version} | {ofe} | {ofe} |\n"
    return changelog[: table.start(2)] + row + "".join(older) + changelog[table.end(2) :]


def prepare(root: Path, version: str, write: bool) -> None:
    if not RELEASE.fullmatch(version):
        raise Failure(f"'{version}' is not a release version MAJOR.MINOR.PATCH")
    readme, changelog = root / "README.md", root / "CHANGELOG.md"
    texts = {
        readme: with_version(readme, version),
        changelog: with_ofe_row(changelog.read_text(encoding="utf-8"), version, minimum_ofe(root)),
        root / RECORD: json.dumps({"documents": merged_record(root, version)}, indent=2) + "\n",
    }
    orders = sorted((root / ORDERS).glob("*.json"))
    if not orders:
        raise Failure(f"{ORDERS} has no orders")
    for path in (root / EXAMPLES / "README.md", *orders):
        texts[path] = with_version(path, version, (ADDRESS,))
    if write:
        before = len(read_record(root))
        for path, text in texts.items():
            path.write_text(text, encoding="utf-8", newline="\n")
        info(f"{RECORD}: {len(read_record(root)) - before} documents recorded; they never change again")


# --- Release notes ---------------------------------------------------------------------------------


def example_addresses(root: Path, version: str) -> dict[str, list[str]]:
    """The public addresses of every dataset's files at the tag, by dataset."""
    datasets = sorted(p.parent for p in (root / EXAMPLES).glob("*/*/dataset-description.json"))
    return {
        folder.relative_to(root / EXAMPLES).as_posix(): [
            f"{RAW}{version}/{path.relative_to(root).as_posix()}" for path in sorted(folder.rglob("*")) if path.is_file()
        ]
        for folder in datasets
    }


def notes_section(root: Path, version: str, files: Path) -> str:
    """Everything about the documents comes from the files of the release, not from the checkout."""
    pack = json.loads((files / DESCRIPTOR).read_bytes())
    rows = [("Definition", (files / name).read_bytes()) for name in pack["definitions"]]
    with tarfile.open(files / pack["artifacts"]) as tar:

        def read(path: str) -> bytes:
            member = tar.extractfile(f"{top_folder(version)}/{path}")
            if member is None:
                raise Failure(f"{pack['artifacts']}: {path} is not a file")
            return member.read()

        kinds = {"profiles": "Profile", "models": "Core model", "crossings": "List of crossings"}
        for entry in json.loads(read("artifacts.json"))["artifacts"]:
            folder = entry["path"].split("/")[0]
            rows.append((kinds.get(folder, folder), read(entry["path"])))
        schemas = f"{top_folder(version)}/schemas/"
        for name in sorted(n for n in tar.getnames() if n.startswith(schemas) and n.endswith(".json")):
            rows.append(("Schema", read(name.removeprefix(f"{top_folder(version)}/"))))
    order = ["Definition", "Profile", "Core model", "List of crossings", "Schema"]
    rows.sort(key=lambda row: (order + [row[0]]).index(row[0]))

    ofe = pack["minimumOfeVersion"]
    lines = [SECTION_START, "", "## Check pack", "", *(line for s in STATEMENTS for line in (s, ""))]
    lines += [f"**Supported OFE versions:** {ofe} or later, tested with {ofe}.", ""]
    lines += ["### Definitions, profiles, core models, lists of crossings and schemas", ""]
    lines += ["| Kind | Id | Version | SHA-256 |", "|---|---|---|---|"]
    for kind, data in rows:
        identifier, document_version = document_key(json.loads(data))
        lines.append(f"| {kind} | `{identifier}` | {document_version} | `{sha256(data)}` |")
    lines += ["", "### Example data", "", "Invented road networks, to order a check without uploading anything."]
    for dataset, addresses in example_addresses(root, version).items():
        lines += ["", f"**{dataset}**", "", *(f"- {address}" for address in addresses)]
    return "\n".join([*lines, "", SECTION_END, ""])


def replace_section(body: str, section: str) -> str:
    earlier = re.compile(re.escape(SECTION_START) + ".*?" + re.escape(SECTION_END), re.S)
    return earlier.sub("", body).rstrip() + "\n\n" + section.strip() + "\n"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[2], help="the repository")
    commands = parser.add_subparsers(dest="command", required=True)
    for name, arguments in {
        "prepare-check": ["version"],
        "prepare-finish": ["version"],
        "assets": ["version", "out"],
        "notes-section": ["version", "files"],
        "replace-section": ["body", "section"],
    }.items():
        command = commands.add_parser(name)
        for argument in arguments:
            command.add_argument(argument, type=str if argument == "version" else Path)
    args = parser.parse_args(argv)
    try:
        if args.command in ("prepare-check", "prepare-finish"):
            prepare(args.root, args.version, write=args.command == "prepare-finish")
        elif args.command == "assets":
            assets(args.root, args.version, args.out)
        elif args.command == "notes-section":
            sys.stdout.write(notes_section(args.root, args.version, args.files))
        else:
            sys.stdout.write(
                replace_section(args.body.read_text(encoding="utf-8"), args.section.read_text(encoding="utf-8"))
            )
    except Failure as failure:
        prefix = "::error::" if os.environ.get("GITHUB_ACTIONS") == "true" else "ERROR: "
        print(prefix + str(failure), file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
