# Changelog

All notable changes to off-checks-interoperability. The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), versions follow [Semantic Versioning](https://semver.org/).

## Supported OFE versions

| Release | Lowest OFF Engine (OFE) | Tested with |
|---|---|---|
| 0.2.0 | 0.4.0 | 0.4.0 |
| 0.1.0 | 0.4.0 | 0.4.0 |

## [0.2.0] - 2027-01-02

### Added
- Two checks for two or more datasets in one version, each with its definition: `common-reference-system` measures which geometries can be brought together in ETRS89, and names positions outside the area and exchanged axes; `combined-identifier-uniqueness` measures which identifiers stay unambiguous across the datasets.
- The check `connected-crossings` for two road networks: at how many agreed crossings the roads of both really meet. It names each crossing where they do not, the roads on both sides and how far their ends are apart.
- The check `comparable-crossing-classes`: at how many agreed crossings the road classes of both sides have a shared meaning, so that one can tell what kind of road goes on. It names each code that nobody abroad can understand and the crossing where that matters. Different classes are only a hint.
- A GeoJSON format for lists of agreed crossings, with its JSON Schema, and the list of the ten crossings of Auria and Borea.
- Two example profiles for both countries together, *INSPIRE Seamless Use – Cross-Border Roads (proposal)* and *Cross-Border Overview Map of Roads (proposal)*. They need the same four measurements and set different limits, so one report can be enough for an overview map and not yet for routing.
- Four ready-made orders that assess Auria and Borea together, one for each combination of their versions.
- A guide, *Check two road networks together* (`docs/cross-border.md`): how to assess two datasets, how to read the gaps, and how to use the profiles at another border.

Everything of release 0.1.0 stays as it is: definitions, profile, models, schema and example data. Reports made with it can still be evaluated.

## [0.1.0] - 2027-01-02

### Added
- Seven checks for spatial data in any data model, each with its definition: identifiers that are there and unique, geometries in the stated reference system, explained elements and codes, and the mandatory values of a core model.
- The dataset description, a small file next to the data that says what its elements mean, with its JSON Schema.
- The road core model 0.1, with code lists from the INSPIRE registry, and ready-made descriptions for INSPIRE road data in GML 4.0 and 5.0.
- The profile *INSPIRE Seamless Use – Roads – Minimum Interoperability Profile (proposal)* 0.1 with six requirements.
- The example countries Auria and Borea, two versions of a road network each, at public addresses.
- A check pack for [off-deploy](https://github.com/open-fitness-framework/off-deploy), and the plug-in on Maven Central.
