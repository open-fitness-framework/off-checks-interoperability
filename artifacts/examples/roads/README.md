# Auria and Borea

Two invented countries with road networks that look real. They show what the checks of this repository measure, and how little is sometimes missing.

**The countries are invented, and so are all identifiers, road numbers, classes, dates and other values.** Only the shapes of the roads come from open data. They are mirrored and moved into the open North Sea. Both gaps below were added by this project and say nothing about the data of the sources.

![Map of the road networks of Auria in the north and Borea in the south, by road class, with the border and ten numbered crossings](map.svg)

## The four datasets

Each folder is a complete dataset: the data, its description `dataset-description.json` and the road core model in `models`. About 340 road links and 240 nodes per country.

| Folder | Data | Requirements met | Decision |
|---|---|---|---|
| [`auria/1`](auria/1) | INSPIRE GML 4.0, ETRS89 in degrees | 6 of 6 | FIT |
| [`auria/2`](auria/2) | the same, one road end corrected | 6 of 6 | FIT |
| [`borea/1`](borea/1) | national road model, GeoPackage, ETRS89 / UTM zone 32 | 5 of 6 | NOT_FIT |
| [`borea/2`](borea/2) | the same data, one more code explained | 6 of 6 | FIT |

The requirements are those of the [roads profile](../../profiles/inspire-seamless-use-roads-proposal-0.1.json), which is a proposal. FIT is no statement of legal compliance. The [README](../../../README.md) of this repository shows how to assess the data yourself.

## The stories behind the gaps

**Borea, class `99`.** Some years ago, Borea handed 24 sections of former main roads over to its regions. In the national road database they got the class `99`, so that nobody would plan works on them by mistake. In Borea everybody knows this. The description of version 1 does not say it, and abroad `99` could mean anything: a closed road, a motorway, or "unknown". One of these roads crosses the border at crossing 7, so the check `comparable-crossing-classes` gives 9 of 10 there. Version 2 has the same data, byte for byte. Its description says in one more line that `99` stands for `secondClass`.

**Auria and Borea, crossing 4.** In version 1, the road of Auria ends 15 m before the point that both countries agreed on; the two road ends are 15 m apart. Each dataset is in good order by itself, so this only shows when both are used together. The check `connected-crossings` measures it, with the [list of the ten agreed crossings](../../crossings/auria-borea-0.1.json): 9 of 10 are connected. In version 2 both roads meet, and it is 10 of 10.

At all other crossings the roads of both countries end at the same point and have the same class.

## Which one is closer to your data?

- **INSPIRE GML:** copy the description of Auria. It is the [ready-made one](../../descriptions/inspire-roads/gml-4.0/dataset-description.json) with title and file name filled in.
- **A data model of your own, as GeoPackage:** copy the [description of Borea](borea/2/dataset-description.json). It says which columns stand for the core model and explains the others: width, surface, last survey and maintenance depot.

## Where the shapes come from

| Country | Source | Terms | Credit |
|---|---|---|---|
| Auria | [Data50](https://atom.cuzk.gov.cz/Data50/Data50.xml) of the Czech Office for Surveying, Mapping and Cadastre ([ČÚZK](https://www.cuzk.cz)) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | © ČÚZK |
| Borea | transport graph GIP of Austria, published by ÖVDAT | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | Datenquelle: [gip.gv.at](https://www.gip.gv.at) |

**What was changed:** an extract was cut out, simplified and thinned ([steps](sources/README.md)); then the shapes were mirrored from east to west and moved as a whole, without scaling. At the crossings the last 400 m were bent by a few metres, so that both sides meet. Classes were adapted at the crossings, and everything else was invented. ČÚZK and ÖVDAT have not checked or approved these files. See also [NOTICE](NOTICE).

## Making the files again

`scripts/generate-road-examples` writes the four datasets, the map and the list of crossings from the two extracts in [`sources`](sources), without network access and always with the same bytes. Never change them by hand.
