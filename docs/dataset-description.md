# Describe your dataset

The checks measure how well others can understand and combine your data. For this they need to know what your object types and properties mean. You say so in two kinds of files, without changing your data:

- **A model file** explains one object type: its properties, units and codes. Often someone has already written it, and you only point to it.
- **`dataset-description.json`** lies next to your data. It says where each property of the model is in your data, and explains what the model does not cover.

Start small. What you have not filled in counts as missing, never as a mistake.

## The smallest description

A folder with this file, named exactly `dataset-description.json`, and your data is a dataset:

```json
{
  "format": "https://open-fitness-framework.org/formats/dataset-description/0.1",
  "title": "Trees of Northtown",
  "language": "en",
  "objectTypes": [ { "file": "trees.gpkg", "source": "tree_register" } ]
}
```

- `language` is the language of your titles and explanations, for example `de` or `en-GB`.
- `file` is a path from the folder of this file, with `/`. `source` is the name of the table, or for GML the name of the object's element.
- Add the reference system with `"crs": "http://www.opengis.net/def/crs/EPSG/0/25832"`, with the EPSG number of your data.

## Point to a model

Copy the model file into your folder, name it in `model`, and say where its properties are:

```json
{
  "file": "trees.gpkg",
  "source": "tree_register",
  "model": "models/tree.json",
  "properties": {
    "treeId": { "from": ["DISTRICT", "TREE_NO"], "separator": "/" },
    "height": { "from": "HEIGHT_M" },
    "species": { "from": "SP", "codes": { "10": "oak", "20": "beech", "99": "" } },
    "condition": {
      "from": "COND",
      "linked": { "file": "trees.gpkg", "source": "tree_visit", "via": "TREE_ID" },
      "codes": { "A": 1, "B": 2, "C": 3 }
    }
  },
  "additions": {
    "SPONSOR": { "title": "Sponsor", "description": "The person or club that paid for the tree.", "type": "string" }
  }
}
```

- **`properties`**: on the left the name in the model, in `from` the name in your data, exactly as written there. A nested property of the model is named by its path: `"address/street": { "from": "STREET" }`.
- **Several fields** form one value: list two to five names and give the `separator` between them. It may be empty (`""`).
- **Codes**: on the left your code, on the right the code of the model. If the model names a vocabulary, the last part of the address is enough (`oak` for `https://example.org/trees/oak`). An empty text says that the model has no such code.
- **`linked`**: the value is stored on another object. `via` is the property of that object that points to this one, and `from` is then a property of that object. In a GeoPackage it holds the key, where the numbers `1` and `1.0` are the same and the texts `1` and `1.0` are not.
  - **In GML a reference names an object** by what comes after the last `#`; without `#`, by the parameter `ID` of a web address; otherwise by its whole text. So `#T1`, `https://example.org/wfs?ID=T1#T1`, `https://example.org/wfs?ID=T1` and `T1` all name `T1`. No address is opened, and the object has to be in the same file.
  - **`to`**: references name the `gml:id` of this object, or in a GeoPackage its key column. If they name something else, say which property: `"to": "TREE_NO"`.
  - **Several elements that point here:** `"via": ["TREE_ID", "OLD_TREE_ID"]`, one to five names. The same object found twice counts once.
- **`additions`**: on the left the name in your data, on the right its explanation, written like a property in a model file. Every addition needs a `type` (`string`, `number`, `integer`, `boolean`, `object` or `array`); a geometry has `"format": "geometry-point"` (or another shape) instead.
- **`prefix`**: if every table numbers its objects from 1, one line makes the numbers unambiguous: `"treeId": { "from": "TREE_NO", "prefix": "https://data.example.org/tree/" }` turns `7` into `https://data.example.org/tree/7`. Only an identifier has a prefix, of 1 to 200 characters.
- **Further identifiers**: additions with the role `id`, as many as you need, each with a `prefix` if you like: `"OLD_NO": { "title": "Old number", "type": "string", "x-ogc-role": "id", "prefix": "old-" }`. The main identifier is that of the model, or without one the first such addition. It must be unique in the whole dataset, a further one within its object type.
- **Without a model** you can explain the whole object type with `title`, `description` and `additions`.

For GML, declare the prefixes and write paths with `/`, starting at the object:

```json
"namespaces": { "pt": "https://example.org/parks-and-trees" }
"street": { "from": "pt:address/pt:Address/pt:street" }
```

An attribute comes last and has an `@`, for example `@gml:id`. The prefixes in your data may differ; only the addresses they stand for must be the same.

The full example describes parks and trees once in GML and once as a GeoPackage, with the same two models: [`artifacts/examples/parks-and-trees`](../artifacts/examples/parks-and-trees). Copy its folder `models` next to each description to use it. An editor that knows JSON Schema can help you while writing, with [`dataset-description-0.1.json`](../artifacts/schemas/dataset-description-0.1.json).

## Write a model

Model files use the open standard [OGC API – Features – Part 5 / Common – Part 3: Schemas 1.0](https://docs.ogc.org/is/23-058r2/23-058r2.html), which is JSON Schema with a few additions. One file explains one object type. See [`tree.json`](../artifacts/examples/parks-and-trees/models/tree.json). Required are `$schema`, `$id` (an address of your own; it is never opened), `"type": "object"`, and a `type` for every property except geometries. Everything has to be in the file: `$ref` is not allowed. For roads there is a ready model, with finished descriptions for INSPIRE data: [the road core model](road-core-model.md). The checks also read the members below and ignore others of JSON Schema:

| Member | Says |
|---|---|
| `title`, `description` | the explanation, for the type, a property or a code |
| `x-ogc-role` | `id` for the identifier, `reference` for a link to another object |
| `x-ogc-unit` | the unit of a number, for example `m` |
| `oneOf` with `const`, `title`, `description` | codes with their explanations; `enum` lists codes without |
| `x-ogc-codelistUri`, `x-ogc-definition` | the address of a vocabulary or definition, never opened |
| `x-ogc-nullValues` | values that stand for nothing, for example `-999` |
| `x-off-language` | the language of the model (our own addition) |

## What counts as explained

Three checks measure how much is explained: `key-element-documentation` the key elements, `element-documentation` all elements, `code-documentation` the codes in your data. Their evidence lists what is missing:

| Code | What to do |
|---|---|
| `NOT_DESCRIBED` | Name the column or property in `properties`, or explain it in `additions`. |
| `NO_EXPLANATION` | Write a `title` or a `description`, for an object type in its model or its entry. |
| `REPEATS_NAME` | Say more than the name: "Width of the carriageway", not "Width". |
| `UNIT_MISSING` | Add `x-ogc-unit` to the number. `"1"` says that it has no unit. |
| `CODE_NOT_EXPLAINED` | Name the code of the model in `codes`, or explain the code in the list of the model or addition. An address of a list alone is not enough, because it is never opened. |

- **Key elements** are object types, identifiers, geometries, relations, codes, numbers and everything you have not described. Text, dates and times are not key.
- **Nested properties in GML:** if you name parts of a property, only these parts count, not the property around them.
- **The evidence shows codes that are not explained,** cut to 50 characters. It shows no other values. So do not describe a column with confidential values as a list of codes.

## Limits

1 MiB per file, 200 object types in a dataset, 1,000 properties in an object type (with nested ones and additions), 10 levels of nested properties, 10,000 codes in a property, 10,000 characters in a title or description. The data may be a GeoPackage or GML 3.2, recognised by its content. In version 0.1 a dataset has at most 100,000 described objects, including linked ones, 1,000 elements in an object type and 10,000 different codes in an element.

## When something is wrong

A check then gives no value but `DESCRIPTION_INVALID`, and its evidence lists up to 100 errors. Each has a code, the file and the place, for example `/objectTypes/0/properties/species/codes/10`. Positions in lists start at 0. In a file that is not valid JSON, the place is a line and a column. If a data file itself cannot be used (the last three codes), the answer is `DATASET_UNREADABLE` instead, with all errors of data and description.

| Code | What to do |
|---|---|
| `DESCRIPTION_MISSING` | Put a file named exactly `dataset-description.json` into the folder with your data, and hand over the folder, not a single file. |
| `DESCRIPTION_NESTED` | Put the datasets side by side; none may lie inside another. |
| `FILE_PATH_INVALID` | Write the path from the folder of the description, with `/`, without `.`, `..` or a leading `/`. |
| `FILE_NOT_FOUND` | Correct the path, including upper and lower case, or add the file. |
| `ENCODING_INVALID` | Save the file as UTF-8. |
| `SYNTAX_INVALID` | Correct the JSON at this line and column; often a comma or a quotation mark is missing just before it. |
| `MEMBER_DUPLICATE` | Keep only one of the two members. |
| `MEMBER_UNKNOWN` | Correct the spelling or remove the member. |
| `MEMBER_MISSING` | Add the member that the message names. |
| `VALUE_INVALID` | Write the value in the form that the message names. |
| `FORMAT_UNKNOWN` | Copy the address in `format` from the example above. |
| `CRS_INVALID` | Write `http://www.opengis.net/def/crs/EPSG/0/` and the number. |
| `OBJECT_TYPE_DUPLICATE` | Describe each table or object type of a file in one entry only. |
| `MODEL_MISSING` | Name the model file in `model`, or use `additions` instead of `properties`. |
| `PROPERTY_UNKNOWN` | Use a name from the model file; write a nested one as a path. |
| `SEPARATOR_MISSING` | Add `separator` beside the list in `from`. |
| `PREFIX_NOT_ALLOWED` | Remove `prefix`, or give the addition the role `id` if it is an identifier. |
| `LINK_TOO_DEEP` | Link only once; a value over two links cannot be described. |
| `CODE_UNKNOWN` | Use a code that the model lists, or an empty text if there is none. |
| `ELEMENT_DUPLICATE` | Remove the element from `additions`; the model explains it already. |
| `MODEL_INVALID` | Correct the model file or the addition as the message says. |
| `REFERENCE_NOT_ALLOWED` | Copy what `$ref` points to into the file. |
| `LIMIT_EXCEEDED` | Stay within the limit that the message names, for example with two datasets instead of one. |
| `SOURCE_NOT_FOUND` | Use the name of a table, or of the object's element in GML, exactly as in the data. A table must be listed in `gpkg_contents`. |
| `SOURCE_IS_VIEW` | Name the table itself, not a view of it. |
| `COLUMN_NOT_FOUND` | Use the name of a column, including upper and lower case. |
| `PATH_INVALID` | Write a path as in the example for GML, with a prefix on every name. |
| `PREFIX_UNKNOWN` | Declare the prefix in `namespaces`. |
| `FORMAT_NOT_SUPPORTED` | Hand over a GeoPackage or GML 3.2. |
| `FILE_UNREADABLE` | Export the file again; it is damaged, incomplete, XML with an error or a document type declaration, or has a table without row numbers. |
| `TOO_MANY_OBJECTS` | Hand over a smaller part of your data. |

## Hints

Hints change no result. `FILE_NOT_DESCRIBED` and `OBJECT_TYPE_NOT_DESCRIBED` name what the description leaves out. `PATH_NEVER_FOUND` names a GML path that no object has: correct it if it is a typing error. `LINK_AMBIGUOUS` counts objects to which several linked objects give different values; these count as empty. `LOOKS_LIKE_CODES` names a text with at most 20 different values in at least 100 objects: if they are codes, list and explain them. `REFERENCE_NOT_FOUND` counts references in `via` that name no object of this type: correct them, or `via` and `to`. `MODEL_DIFFERS` says that your copy of a model is not the one the check uses. `PARTS_NOT_DESCRIBED` names a part of a GML property that you left out although you named others. `IDENTIFIER_IS_ROW_NUMBER` names a table whose main identifier is only its key column: such numbers often change with every export, so use a lasting one if you have it. `PREFIX_MISSING` counts objects whose identifier another dataset uses too, while the description gives it no `prefix`: if they name different things, add a prefix of your own.
