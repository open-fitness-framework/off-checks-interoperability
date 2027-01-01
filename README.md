# off-checks-interoperability

Checks for the [OFF Engine](https://github.com/open-fitness-framework/off-engine) that measure how well spatial data can be understood and combined, whatever its data model: identifiers, spatial reference, documentation, and whether two road networks connect at the border. Part of the [Open Fitness Framework](https://github.com/open-fitness-framework/off-specification) (OFF, tracking `0.3-draft`).

The checks come with proposed fitness profiles for the goals of the revised INSPIRE Directive. The Directive is not adopted yet. The profiles are proposals, their limits are ours, and a decision of FIT is not a statement of legal compliance.

**Status:** in development, no release yet. Scope and background: [docs/briefing.md](docs/briefing.md) and [docs/PRD.md](docs/PRD.md); planned features: [features/INDEX.md](features/INDEX.md).

## Describe your data

The checks compare your data with a small file next to it. [docs/dataset-description.md](docs/dataset-description.md) explains it, with an example. For roads there is a small common model with finished descriptions for INSPIRE data: [docs/road-core-model.md](docs/road-core-model.md).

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
