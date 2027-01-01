# The road core model

Two countries describe their roads in different ways. The road core model is a small set of elements that both can have with the same meaning, so that their data can be used together. It is a proposal, derived from the INSPIRE data specification on transport networks, and a minimum: your own data may hold much more.

The model is two files, one for each object type: [`road-link.json`](../artifacts/models/road-core/0.1/road-link.json) and [`road-node.json`](../artifacts/models/road-core/0.1/road-node.json). You do not change your data. You say in a [dataset description](dataset-description.md) where each element is.

## What it contains

| Object type | Property | What it means | Mandatory |
|---|---|---|---|
| road link | `id` | names this stretch of road and no other, and stays the same | yes |
| road link | `geometry` | the line along the middle of the road, from start node to end node | yes |
| road link | `startNode`, `endNode` | the road nodes where the line begins and ends | yes |
| road link | `functionalRoadClass` | how important the road is in its network, one of 10 classes | yes |
| road link | `formOfWay` | what the road is like, for example a motorway, one of 12 forms | no |
| road link | `nationalRoadNumber` | the number in the country, for example `A1` | no |
| road link | `europeanRouteNumber` | the number of the E-road, for example `E50` | no |
| road node | `id` | names this node and no other, and stays the same | yes |
| road node | `geometry` | the point where the connected lines meet | yes |
| road node | `formOfRoadNode` | what the node does, for example a junction, one of 8 forms | no |

**Why these are mandatory:** without an identifier nobody can refer to a road. Without start and end node, only the lines say how roads connect, and that is uncertain at bridges. Without a class, nobody can pick the main roads of both networks. Everything else helps, but use across borders works without it.

**Where the core asks for more than INSPIRE:** INSPIRE allows a road link without start node, without end node and without a road class. Valid INSPIRE data can therefore have gaps here. That is no mistake in your data; it shows what others will miss.

**Classes are ranks, not kinds of road.** The registry defines `mainRoad` as "the most important roads in a given network". The same class in two countries need not mean the same kind of road.

The codes are the addresses of the entries in the [INSPIRE registry](https://inspire.ec.europa.eu/codelist), with its names and definitions.

## You have INSPIRE road data

1. Put your GML file into a folder. Take the description for your version and put it next to it: [GML 4.0](../artifacts/descriptions/inspire-roads/gml-4.0/dataset-description.json) or [GML 5.0](../artifacts/descriptions/inspire-roads/gml-5.0/dataset-description.json).
2. Create a folder `models` there and copy both model files into it.
3. In the description, fill in `title`, `language` and `crs`, and replace `roads.gml` with the name of your file. It stands there six times, so use "replace all".

The version is in the addresses at the top of your file: `http://inspire.ec.europa.eu/schemas/tn-ro/4.0` or `…/5.0`. A small [example](../artifacts/examples/inspire-roads) for each version shows data that has everything.

Real files differ. These changes are often needed:

- **The data has no E-roads, no road numbers or no nodes:** a check then says `SOURCE_NOT_FOUND`. Remove the property with that place from `properties`, or the whole entry of an object type. If it was mandatory, it counts as missing.
- **References use the local id, not the `gml:id`:** add `"to": "net:inspireId/base:Identifier/base:localId"` beside `via`. The hint `REFERENCE_NOT_FOUND` tells you that references lead nowhere.
- **References are in another element,** for example `net:SimpleLinearReference`: add the path to the list in `via`, here `net:networkRef/net:SimpleLinearReference/net:element`. The list takes up to five.
- **Roads or classes refer to a link sequence** instead of links: a description cannot follow two steps. Add references to the links themselves.
- **The data is split into several files:** references are only followed within one file, so keep links, classes and roads together.

Hints named `PATH_NEVER_FOUND` are normal here: the description also explains what INSPIRE allows but your data does not use.

## You have a national model

Say for each property of the core where it is in your data. Here the table `STRASSE` has the class in a column of its own:

```json
{
  "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
  "title": "National roads",
  "language": "en",
  "crs": "http://www.opengis.net/def/crs/EPSG/0/25832",
  "objectTypes": [
    {
      "file": "roads.gpkg",
      "source": "STRASSE",
      "model": "models/road-link.json",
      "properties": {
        "id": { "from": "NR" },
        "geometry": { "from": "GEOM" },
        "startNode": { "from": "VON" },
        "endNode": { "from": "NACH" },
        "functionalRoadClass": { "from": "KLASSE", "codes": { "A": "mainRoad", "B": "firstClass" } }
      }
    },
    {
      "file": "roads.gpkg",
      "source": "KNOTEN",
      "model": "models/road-node.json",
      "properties": { "id": { "from": "NR" }, "geometry": { "from": "GEOM" } }
    }
  ]
}
```

- **Classes:** give your most important roads `mainRoad`, the next `firstClass`, and so on. If you have fewer classes, leave the last ones out.
- **Several tables with roads** may all use `road-link.json`; all count.
- **Your other columns** go into `additions`, as the [guide](dataset-description.md) explains.

## What the check tells you

`mandatory-element-completeness` measures how many of the mandatory values your data has: 1 means all. What is mandatory comes from the model that the profile names, not from your copy.

| Code | What to do |
|---|---|
| `OBJECT_TYPE_MISSING` | Describe a table or object type with this model, for example your road nodes. Until then it counts like your largest object type, with nothing filled in. |
| `ELEMENT_NOT_LOCATED` | Say in `properties` where the element is. |
| `ELEMENT_NEVER_FILLED` | Fill it in, or correct its place in the description. |
| `VALUE_MISSING`, `VALUE_MISSING_WITH_REASON` | Fill in the value of these objects. |
| `VALUE_AMBIGUOUS` | Keep one value for each object, for example one class for a link. |
| `MODEL_DIFFERS` (hint) | Copy the model file again; yours was changed. |
| `REFERENCE_NOT_FOUND` (hint) | Correct the references, or `via` and `to` in the description. |
