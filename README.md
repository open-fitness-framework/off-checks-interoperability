# off-checks-interoperability

Checks for the [OFF Engine](https://github.com/open-fitness-framework/off-engine) that measure how well spatial data can be understood and combined, whatever its data model: identifiers, spatial reference, documentation, and whether two road networks connect at the border. Part of the [Open Fitness Framework](https://github.com/open-fitness-framework/off-specification) (OFF, tracking `0.3-draft`).

The checks come with proposed fitness profiles for the goals of the revised INSPIRE Directive. The Directive is not adopted yet. The profiles are proposals, their limits are ours, and a decision of FIT is not a statement of legal compliance.

**Status:** release 0.2.0, see the [changelog](CHANGELOG.md).

## What the checks measure

Each check gives a number from 0 to 1, the counts behind it, and a list of what is missing with its place.

| Check | Share of |
|---|---|
| `identifier-completeness` | objects that have an identifier |
| `identifier-uniqueness` | identifiers that occur only once |
| `spatial-reference-consistency` | geometries in the reference system that the description names |
| `key-element-documentation` | key elements that are explained: object types, identifiers, geometries, relations, codes, numbers |
| `element-documentation` | all elements that are explained |
| `code-documentation` | codes in the data that are explained |
| `mandatory-element-completeness` | mandatory values of a core model that are there |

The profile [*INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)*](artifacts/profiles/inspire-seamless-use-roads-proposal-0.1.json) uses six of them and asks for 1 in each. Every requirement says why, and where it comes from.

Four more checks, new in 0.2, are for two datasets that stand side by side in one folder, for example the road networks of two countries: `common-reference-system`, the share of geometries whose coordinates can be brought into one reference system (ETRS89), `combined-identifier-uniqueness`, the share of identifiers that no other dataset uses, `connected-crossings`, the share of [agreed crossings](artifacts/crossings/auria-borea-0.1.json) at which the roads of two networks meet, and `comparable-crossing-classes`, the share of these crossings at which the road classes of both sides have a shared meaning. Two example profiles use them with different limits, [cross-border roads](artifacts/profiles/seamless-use-cross-border-roads-proposal-auria-borea-0.1.json) and an [overview map](artifacts/profiles/cross-border-overview-map-proposal-auria-borea-0.1.json), so one report can be enough for a map and not yet for routing. [Check two road networks together](docs/cross-border.md) shows how to run them and how to use them at your border.

## Describe your GeoPackage

The checks compare your data with a small file next to it. You do not change your data.

1. Put your GeoPackage into a folder of its own, for example `my-roads/roads.gpkg`.
2. Copy the two files of the [road core model](artifacts/models/road-core/0.1) into `my-roads/models/`.
3. Write `my-roads/dataset-description.json`. It says for each table which columns stand for the elements of the core model, and explains your other columns:

```json
{
  "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
  "title": "National roads", "language": "en", "crs": "http://www.opengis.net/def/crs/EPSG/0/25832",
  "objectTypes": [{
      "file": "roads.gpkg", "source": "ROADS", "model": "models/road-link.json",
      "properties": {
        "id": { "from": "ROAD_NO", "prefix": "https://data.example.org/road/" }, "geometry": { "from": "GEOM" },
        "startNode": { "from": "NODE_A" }, "endNode": { "from": "NODE_B" },
        "functionalRoadClass": { "from": "CLASS", "codes": { "1": "mainRoad", "2": "firstClass" } }
      },
      "additions": { "WIDTH": { "title": "Width of the carriageway", "type": "number", "x-ogc-unit": "m" } }
  }]
}
```

Describe the table of your road nodes in the same way, with `models/road-node.json`. A complete description to copy from is that of [Borea](artifacts/examples/roads/borea/2/dataset-description.json), an invented country. What you have not filled in yet counts as missing, never as a mistake, so start small.

## Assess it

You need Java 21 or later and a copy of this repository. Run the commands in its folder.

1. Download the engine, [`off-engine-cli-0.4.0-all.jar`](https://repo1.maven.org/maven2/org/open-fitness-framework/off-engine-cli/0.4.0/off-engine-cli-0.4.0-all.jar), and save it here as `ofe.jar`.
2. Build the plug-in.

```sh
./mvnw -B package
mkdir -p my-check/plugins
cp target/off-checks-interoperability-*.jar my-check/plugins/
```

3. Make a key. The engine signs every report with it; keep it to yourself.

```sh
java -jar ofe.jar keys generate --issuer https://example.org/me --out my-check/key.jwk
```

4. Assess the data. This is version 1 of Borea; for your own data, change `--data` and the three ids.

```sh
java -jar ofe.jar assess \
  --data artifacts/examples/roads/borea/1 \
  --asset-id https://example.org/roads \
  --representation-id https://example.org/roads/geopackage \
  --snapshot-id https://example.org/roads/geopackage/1 \
  --profile-file artifacts/profiles/inspire-seamless-use-roads-proposal-0.1.json \
  --artifact-dir artifacts \
  --plugin-dir my-check/plugins \
  --issuer https://example.org/me \
  --signing-key my-check/key.jwk \
  --evidence-base-url https://example.org/evidence/ \
  --evidence-dir my-check/evidence \
  --decoded --out my-check/report.json
```

Nothing is sent anywhere: the addresses are only names. Without `--decoded` you get the signed report, which others can verify.

## Read the result

`my-check/report.json` has one record for each requirement (`assertions`), with `value` and `details`. The details are the counts, for example 4 of 5 codes explained. What is missing is in the evidence:

```sh
sed -n '/"gaps": \[$/,/^  \]/p' my-check/evidence/*
```

For Borea this shows one gap: the class `99` in the column `STR_KL`, used by 24 road sections, is not explained. [Version 2](artifacts/examples/roads/borea/2) has the same data and one more line in the description. Nothing in the output means that every value is 1.

The engine measures, it does not decide. With this profile a dataset is FIT if all six values are 1, otherwise NOT_FIT. The [OFF Evaluator](https://github.com/open-fitness-framework/off-evaluator) makes this decision from the signed report; another profile can set other limits for the same measurements.

## Install

With [off-deploy](https://github.com/open-fitness-framework/off-deploy), which verifies the origin, and installs definitions and profiles too:

```sh
off-deploy pack install off-checks-interoperability@0.2.0
```

Two packs with checks, for example this one and `off-checks-inspire-tn`, need `RUNNER_MEMORY` of at least 3416 MiB (`RUNNER_MEMORY=3416M` in `.env`). Without `off-deploy`, download the plug-in and the artifacts, and check that they are unchanged and who built them:

```sh
VERSION=0.2.0
BASE="https://github.com/open-fitness-framework/off-checks-interoperability/releases/download/v$VERSION"
curl -fL --remote-name-all "$BASE/off-checks-interoperability-$VERSION.jar" "$BASE/off-checks-interoperability-artifacts-$VERSION.tar.gz" "$BASE/SHA256SUMS"
sha256sum --check --ignore-missing SHA256SUMS
gh attestation verify SHA256SUMS --repo open-fitness-framework/off-checks-interoperability
gh attestation verify "off-checks-interoperability-$VERSION.jar" --repo open-fitness-framework/off-checks-interoperability --signer-repo thorsten-reitz/factory-pipelines
tar -xzf "off-checks-interoperability-artifacts-$VERSION.tar.gz"
```

The last check works for every other file of the release too. Put the JAR into the plug-in directory of the engine; the unpacked folder is its artifact directory. On Maven Central, the plug-in is `org.open-fitness-framework:off-checks-interoperability`.

## Example data to order a check on

These addresses always give the same files. An order names all four files of a dataset, with the paths shown here. Ready-made orders for both countries together are in the [examples](artifacts/examples/roads/README.md#both-countries-together).

| Dataset | Files |
|---|---|
| Auria 1 | [auria-roads.gml](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/1/auria-roads.gml) · [dataset-description.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/1/dataset-description.json) · [models/road-link.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/1/models/road-link.json) · [models/road-node.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/1/models/road-node.json) |
| Auria 2 | [auria-roads.gml](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/2/auria-roads.gml) · [dataset-description.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/2/dataset-description.json) · [models/road-link.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/2/models/road-link.json) · [models/road-node.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/auria/2/models/road-node.json) |
| Borea 1 | [borea-roads.gpkg](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/1/borea-roads.gpkg) · [dataset-description.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/1/dataset-description.json) · [models/road-link.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/1/models/road-link.json) · [models/road-node.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/1/models/road-node.json) |
| Borea 2 | [borea-roads.gpkg](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/2/borea-roads.gpkg) · [dataset-description.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/2/dataset-description.json) · [models/road-link.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/2/models/road-link.json) · [models/road-node.json](https://raw.githubusercontent.com/open-fitness-framework/off-checks-interoperability/v0.2.0/artifacts/examples/roads/borea/2/models/road-node.json) |

## Files from strangers

Data and descriptions are treated as untrusted. The plug-in opens only the files that a description names, uses no network and starts no processes.

- **GeoPackage** is opened read-only, without extensions, attached databases or trusted schema. Images are never loaded, coordinates only by `common-reference-system` and the two checks of crossings.
- **GML** is read as a stream. A document type declaration is refused, and no address in the file is opened.
- **Limits:** 100,000 described objects per dataset; 1,000 elements per object type, and in GML 1,000 more nested names; 10,000 different codes per element; 1,000,000 links; 1,000 object types without description in a GML file; 16 MiB per text, for the needed texts of an object and for a geometry whose coordinates are read; 100,000 geometries per object in GML if coordinates are read; in GML 100 levels, 100 attributes per element and 1,000 characters per name. Above a limit, a check gives no value and names the limit.
- **Results** contain no values from the data, with one exception: the evidence shows codes that are not explained, with at most 50 characters. Positions of crossings come from the public list, shared codes from the core model.

## More

- [The examples Auria and Borea](artifacts/examples/roads/README.md): two road networks, one in INSPIRE GML and one in a national model, with a map
- [Check two road networks together](docs/cross-border.md): the cross-border checks and profiles, also for other borders
- [Describe your dataset](docs/dataset-description.md): the whole format, and what each gap asks you to do
- [The road core model](docs/road-core-model.md), with ready-made descriptions for INSPIRE road data
- [Background](docs/briefing.md), [goals](docs/PRD.md), [planned features](features/INDEX.md) and [changes](CHANGELOG.md)
- To build it: `./mvnw -B verify` with Java 21 or later. License: [Apache License 2.0](LICENSE)
