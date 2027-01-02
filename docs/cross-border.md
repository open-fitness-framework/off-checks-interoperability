# Check two road networks together

Your data can be in good order, and that of your neighbour too, and still the roads do not meet at the border. Four checks look at both at once. This guide shows how to run them on the example countries Auria and Borea, how to read the result, and what to change for your own border.

## What the four checks measure

| Check | Share of | Typical gap |
|---|---|---|
| `common-reference-system` | geometries that can be brought into one reference system, ETRS89 | latitude and longitude exchanged |
| `combined-identifier-uniqueness` | identifiers that the other dataset does not use | both count from 1, without a prefix |
| `connected-crossings` | agreed crossings at which a road of each side ends, close enough to the other | the two road ends are 15 m apart |
| `comparable-crossing-classes` | agreed crossings at which the road classes of both sides have a shared meaning | a class that only one country knows |

Two profiles ask for the same four measurements: [cross-border roads](../artifacts/profiles/seamless-use-cross-border-roads-proposal-auria-borea-0.1.json) wants 1 in each, the [overview map](../artifacts/profiles/cross-border-overview-map-proposal-auria-borea-0.1.json) is content with 0.9 at the crossings. So one report serves both decisions. They are proposals and **examples for Auria and Borea only**: with other data, every crossing of their list is `ROAD_MISSING`.

## Assess both together

First do steps 1 to 3 of "Assess it" in the [README](../README.md#assess-it): engine, plug-in and key. Then put each dataset, with its description, into a folder of its own, with any name.

```sh
mkdir -p my-border/data
cp -R artifacts/examples/roads/auria/1 my-border/data/auria
cp -R artifacts/examples/roads/borea/1 my-border/data/borea
java -jar ofe.jar assess \
  --data my-border/data \
  --asset-id https://example.org/border --representation-id https://example.org/border/files \
  --snapshot-id https://example.org/border/files/1 \
  --profile-file artifacts/profiles/seamless-use-cross-border-roads-proposal-auria-borea-0.1.json \
  --artifact-dir artifacts \
  --plugin-dir my-check/plugins \
  --issuer https://example.org/me --signing-key my-check/key.jwk \
  --evidence-base-url https://example.org/evidence/ --evidence-dir my-border/evidence \
  --decoded --out my-border/report.json
```

With only one dataset in the folder, three of the four give no value and say `SECOND_DATASET_MISSING` or `TWO_NETWORKS_NEEDED`. The decision is then not FIT.

## Read the result

The four values, in the order of the table, and then what is missing:

```sh
grep -o '"value":"[0-9.]*"' my-border/report.json
sed -n '/"gaps": \[$/,/^  \]/p' my-border/evidence/*
```

Here the values are 1, 1, 0.9 and 0.9, and there are two gaps. A gap has the crossing with its position, and `sides`: the roads, with folder, file and row number or `gml:id`. The engine only measures; the [OFF Evaluator](https://github.com/open-fitness-framework/off-evaluator) decides with a profile: NOT_FIT for cross-border roads, FIT for the overview map.

| Code | What it says | What helps |
|---|---|---|
| `TOO_FAR_APART` | both roads are there, their ends are `distance` apart | agree on the point, then move one end or both |
| `ROAD_MISSING` | no road of the named folder ends near the crossing | deliver the road, or correct the list |
| `NOT_ON_MAIN_NETWORK` | the road is there, but not connected with the rest of its network | check its nodes, or whether the data was cut too narrowly |
| `CLASS_NOT_EXPLAINED` | the code in `codeInUse` has no shared meaning | map it in the description, as for any [code](dataset-description.md) |
| `CLASS_MISSING` | the road has no class, or several | fill it in |

No gap says which side has to change. Crossings that are in order are only counted. Hints, such as `CLASS_DIFFERS`, change no value.

## Use it at your border

**1. Cut out the border region.** Do not assess whole countries: only the roads near the border matter, and a small extract is quicker and easier to look at. Take whole links and never cut one in two, because a cut makes an end that does not exist. Make the region wide enough that the roads of each side stay connected with each other. If they do not, the evidence has the hint `SEPARATE_PARTS`, and crossings may be `NOT_ON_MAIN_NETWORK`.

**2. Write the list of crossings** that both sides agree on: GeoJSON, longitude first, with an id of your own. This one has two crossings; the [schema](../artifacts/schemas/crossings-0.1.json) explains every member.

```sh
mkdir -p my-border/artifacts
cat > my-border/artifacts/crossings.json <<'END'
{
  "type": "FeatureCollection",
  "format": "https://open-fitness-framework.org/formats/crossings/0.1",
  "id": "https://example.org/crossings/my-border/0.1",
  "title": "Agreed crossings at my border",
  "features": [
    { "type": "Feature", "id": "A", "properties": { "title": "Old bridge" },
      "geometry": { "type": "Point", "coordinates": [7.8260614, 55.6130841] } },
    { "type": "Feature", "id": "B", "properties": { "title": "Motorway" },
      "geometry": { "type": "Point", "coordinates": [7.0876612, 55.4187944] } }
  ]
}
END
```

**3. Copy the profile and change id, name, list and digest.** The digest is the SHA-256 of the list. This prints it:

```sh
sha256sum my-border/artifacts/crossings.json
```

It stands in the profile twice, and once in an index from which the engine finds the list. These commands write both; choose your own names:

```sh
profile=artifacts/profiles/seamless-use-cross-border-roads-proposal-auria-borea-0.1.json
old=$(sha256sum artifacts/crossings/auria-borea-0.1.json | cut -d ' ' -f 1)
new=$(sha256sum my-border/artifacts/crossings.json | cut -d ' ' -f 1)
sed -e 's#"https://open-fitness-framework.org/profiles/.*"#"https://example.org/profiles/my-border/0.1"#' \
  -e 's#"https://open-fitness-framework.org/crossings/.*"#"https://example.org/crossings/my-border/0.1"#' \
  -e 's/"name": ".*"/"name": "Roads across my border"/' \
  -e "s/$old/$new/" "$profile" > my-border/profile.json
cat > my-border/artifacts/artifacts.json <<END
{ "artifacts": [ { "id": "https://example.org/crossings/my-border/0.1", "path": "crossings.json",
  "digest": { "algorithm": "sha-256", "value": "$new" } } ] }
END
```

Then open `my-border/profile.json` and rewrite the description of the purpose, which still speaks of Auria and Borea. Tolerance (5 m), search radius (50 m) and limits are our proposals; set what your purpose needs. Once others use a list or profile, never change it: give the new one a new id.

**4. Assess** as above, with your profile and both folders of pinned files:

```sh
java -jar ofe.jar assess --data my-border/data --asset-id https://example.org/border \
  --representation-id https://example.org/border/files --snapshot-id https://example.org/border/files/1 \
  --profile-file my-border/profile.json --artifact-dir artifacts --artifact-dir my-border/artifacts \
  --plugin-dir my-check/plugins --issuer https://example.org/me --signing-key my-check/key.jwk \
  --evidence-base-url https://example.org/evidence/ --evidence-dir my-border/my-evidence \
  --decoded --out my-border/my-report.json
```

With the example data, one of the two crossings is connected (0.5), because crossing B is the one where the road ends are 15 m apart.

Ready-made orders for an OFF Engine that runs as a service are in the [examples](../artifacts/examples/roads/README.md#both-countries-together).
