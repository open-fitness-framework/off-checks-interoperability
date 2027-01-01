# off-checks-interoperability

Checks for the [OFF Engine](https://github.com/open-fitness-framework/off-engine) that measure how well spatial data can be understood and combined, whatever its data model: identifiers, spatial reference, documentation, and whether two road networks connect at the border. Part of the [Open Fitness Framework](https://github.com/open-fitness-framework/off-specification) (OFF, tracking `0.3-draft`).

The checks come with proposed fitness profiles for the goals of the revised INSPIRE Directive. The Directive is not adopted yet. The profiles are proposals, their limits are ours, and a decision of FIT is not a statement of legal compliance.

**Status:** in development, no release yet. Scope and background: [docs/briefing.md](docs/briefing.md) and [docs/PRD.md](docs/PRD.md); planned features: [features/INDEX.md](features/INDEX.md).

## Describe your data

The checks compare your data with a small file next to it. [docs/dataset-description.md](docs/dataset-description.md) explains it, with an example.

## Build

Java 21 or later:

```sh
./mvnw -B verify
```

## License

[Apache License 2.0](LICENSE)
