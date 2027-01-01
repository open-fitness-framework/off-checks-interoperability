# off-checks-interoperability

Checks for the [OFF Engine](https://github.com/open-fitness-framework/off-engine) that measure how well spatial data can be understood and combined, whatever its data model: identifiers, spatial reference, documentation, and whether two road networks connect at the border. Part of the [Open Fitness Framework](https://github.com/open-fitness-framework/off-specification) (OFF, tracking `0.3-draft`).

The checks come with proposed fitness profiles for the goals of the revised INSPIRE Directive. The Directive is not adopted yet. The profiles are proposals, their limits are ours, and a decision of FIT is not a statement of legal compliance.

**Status:** in development, no release yet. Scope and background: [docs/briefing.md](docs/briefing.md) and [docs/PRD.md](docs/PRD.md); planned features: [features/INDEX.md](features/INDEX.md).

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

## Describe your GeoPackage

The checks compare your data with a small file next to it. You do not change your data.

1. Put your GeoPackage into a folder of its own, for example `my-roads/roads.gpkg`.
2. Copy the two files of the [road core model](artifacts/models/road-core/0.1) into `my-roads/models/`.
3. Write `my-roads/dataset-description.json`. It says for each table which columns stand for the elements of the core model, and explains your other columns:

```json
{
  "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
  "title": "National roads",
  "language": "en",
  "crs": "http://www.opengis.net/def/crs/EPSG/0/25832",
  "objectTypes": [
    {
      "file": "roads.gpkg",
      "source": "ROADS",
      "model": "models/road-link.json",
      "properties": {
        "id": { "from": "ROAD_NO", "prefix": "https://data.example.org/road/" },
        "geometry": { "from": "GEOM" },
        "startNode": { "from": "NODE_A" },
        "endNode": { "from": "NODE_B" },
        "functionalRoadClass": { "from": "CLASS", "codes": { "1": "mainRoad", "2": "firstClass" } }
      },
      "additions": {
        "WIDTH": { "title": "Width of the carriageway", "type": "number", "x-ogc-unit": "m" }
      }
    }
  ]
}
```

Describe the table of your road nodes in the same way, with `models/road-node.json`. A complete description to copy from is that of [Borea](artifacts/examples/roads/borea/2/dataset-description.json), an invented country. What you have not filled in yet counts as missing, never as a mistake, so start small.

## Assess it

You need Java 21 or later and a copy of this repository. Run the commands in its folder.

1. Download the engine, [`off-engine-cli-0.4.0-all.jar`](https://repo1.maven.org/maven2/org/open-fitness-framework/off-engine-cli/0.4.0/off-engine-cli-0.4.0-all.jar), and save it here as `ofe.jar`.
2. Build the plug-in. From release 0.1 on, you can download it instead.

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

## More

- [The examples Auria and Borea](artifacts/examples/roads/README.md): two road networks, one in INSPIRE GML and one in a national model, with a map
- [Describe your dataset](docs/dataset-description.md): the whole format, and what each gap asks you to do
- [The road core model](docs/road-core-model.md), with ready-made descriptions for INSPIRE road data

## Files from strangers

Data and descriptions are treated as untrusted. The plug-in opens only the files that a description names, uses no network and starts no processes.

- **GeoPackage** is opened read-only, without extensions, attached databases or trusted schema. Images and coordinates are not loaded.
- **GML** is read as a stream. A document type declaration is refused, and no address in the file is opened.
- **Limits:** 100,000 described objects per dataset; 1,000 elements per object type, and in GML 1,000 more nested names; 10,000 different codes per element; 1,000,000 links; 1,000 object types without description in a GML file; 16 MiB per text and for the needed texts of an object; in GML 100 levels, 100 attributes per element and 1,000 characters per name.

Above a limit, a check gives no value and names the limit. Results contain no values from the data, with one exception: the evidence shows codes that are not explained, with at most 50 characters.

## Build

Java 21 or later:

```sh
./mvnw -B verify
```

## License

[Apache License 2.0](LICENSE)
