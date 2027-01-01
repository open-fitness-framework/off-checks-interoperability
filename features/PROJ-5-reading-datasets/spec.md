# PROJ-5: Reading Datasets: GeoPackage and GML

**Status:** Planned
**Created:** 2027-01-01

The checks see a dataset through one view, whatever its format: which object types it has, which elements they have, how often an element has a value, which codes occur, and which coordinate reference systems are used. This feature builds that view from the data and the dataset description (PROJ-4).

**Words used here:** an *element* is a column of a table, or a direct property of an object in GML. A *nested element* is a part inside such a property.

## Dependencies
- PROJ-3 (Plug-in wiring): evidence, test harness, use of the engine's SQLite library
- PROJ-4 (Dataset description): the checked description with models, sources, composed and linked values, including nested elements (AC-27 there)
- Template: `open-fitness-framework/off-checks-inspire-tn`, PROJ-4 (GML reading). Its code may be taken over (Apache 2.0) and must lose every name of a road or INSPIRE type.

## User Stories
- As the factory building PROJ-6 to PROJ-8 and PROJ-23, I want one view of a dataset, so that no check knows whether the data is a GeoPackage or GML.
- As a data provider, I want the same data to give the same numbers in both formats, so that the choice of a format is neither rewarded nor punished.
- As a data provider, I want to learn at once when my description names a table or column that does not exist, so that I do not search for a gap that is only a typing error.
- As an operator, I want files from strangers to be read safely and with limited memory, so that a broken or hostile file cannot harm the engine.

## Out of Scope
- The checks and their results (PROJ-6 to PROJ-8, PROJ-23)
- Coordinates, start and end points of lines, transformations, and two datasets in one check (PROJ-11)
- More than 100,000 objects in a dataset (PROJ-18)
- GeoJSON, GeoParquet and other formats (PROJ-21). The view must allow nested elements, because these formats have them too.
- Checking data against an XML Schema or the GeoPackage standard
- Validity of geometries
- Following references to other objects, apart from linked values of the description
- GML 3.1 and older

## Acceptance Criteria

**Files**
- [ ] AC-1: Given a dataset, when it is read, then exactly the data files that its description names are opened, each through the list of files the engine hands over. The format is recognised from the content, never from the name: GeoPackage (SQLite with the GeoPackage `application_id`) or XML with the namespace of GML 3.2. Anything else gives `FORMAT_NOT_SUPPORTED` with the file.
- [ ] AC-2: Given a file in the folder of the dataset that is neither a data file, a model nor the description, then it is not opened, and the view has the hint `FILE_NOT_DESCRIBED`.
- [ ] AC-3: Given a file that cannot be read to its end (cut off, damaged, not well-formed), then the result is the error `FILE_UNREADABLE` with the file and, for GML, line and column. No numbers of a partly read dataset are offered to a check.

**Object types and objects**
- [ ] AC-4: Given a GeoPackage, then its object types are the tables listed in `gpkg_contents` as `features` or `attributes`, its objects the rows, and the address of an object is the row number (`rowid`).
- [ ] AC-5: Given a GML file, then its objects are the members of the collection (the root element itself if it is no collection, otherwise the direct children of the member properties), its object types their element names, and the address of an object is its `gml:id`, or its position in the file if it has none.
- [ ] AC-6: Given an entry of the description, then `source` is matched exactly: the table name, or for GML the element name with a prefix that the description declares in `namespaces`. A table or element name that does not occur gives the error `SOURCE_NOT_FOUND`, a prefix that is not declared `PREFIX_UNKNOWN`, and a view instead of a table `SOURCE_IS_VIEW`.
- [ ] AC-7: Given an object type in the data files that the description does not mention, then it does not count as part of the dataset. The view has the hint `OBJECT_TYPE_NOT_DESCRIBED` with its name and its number of objects.

**Elements**
- [ ] AC-8: Given a described object type, then the view lists every element that occurs in the data, described or not, with its name as in the data: every column of the table, or every direct property that occurs in at least one object. The geometry column and the key column are elements like any other. Only `gml:boundedBy` is left out, because programs compute it.
- [ ] AC-9: Given an element that is neither used in `properties` nor explained in `additions`, then the view marks it as not described.
- [ ] AC-10: Given a property in GML that contains further elements, then it counts as one element. A nested element counts as an element of its own exactly when the description names it: as a path into the property in `from` or `additions`, or as the place of a nested property of the model (PROJ-4 AC-7). The view says which element contains it. All other nested elements are available as a list of names with their number, without counting.
- [ ] AC-11: Given a name or path in the description, then for a GeoPackage it is the exact column name, whatever characters it has. For GML it is a path of element names with declared prefixes, separated by `/` and starting at the object, whose last step may be an attribute (`@prefix:name`). Any other form gives `PATH_INVALID`.
- [ ] AC-12: Given a column that does not exist, then the result is the error `COLUMN_NOT_FOUND`. Given a path in GML that occurs in no object, then it is no error, because GML leaves out what is empty: the element counts as having no value anywhere, and the view has the hint `PATH_NEVER_FOUND`.

**Values**
- [ ] AC-13: Given an element, then the view has three numbers that add up to the number of objects of its type: **with value**, **empty with a reason** and **empty**.
- [ ] AC-14: Given a column, then `NULL` and an empty text are empty. Given a property in GML, then it has a value if it, or an element inside it, has text other than spaces, or an `xlink:href`. Without a value it is empty with a reason if it has a `nilReason`, and empty otherwise, also when it is missing.
- [ ] AC-15: Given a value that the model lists in `x-ogc-nullValues`, then it is empty. If the model explains this value as a code, it is empty with a reason.
- [ ] AC-16: Given an element of the kind `code`, then the view has every distinct code with its number of objects, the address of the first one, and the code of the model it stands for, or none. Codes are compared exactly, after removing spaces around them. For a property that only has an `xlink:href`, the address in it is the code.
- [ ] AC-17: Given a property of the description with several fields, then its value is the joined text. It is empty if one of its fields is empty.
- [ ] AC-18: Given a linked value, then the view finds the object that points to this one through `via` and takes its value. For GML, `via` is matched against the `gml:id` after the `#` of a reference within the same file, for a GeoPackage against the key column. No such object counts as empty. Several with the same value count as this value, several with different values give no value and the hint `LINK_AMBIGUOUS` with the number of objects.
- [ ] AC-19: Given an element with the role `id`, then the checks can go through all its values with the address of each object, without the whole list being kept in memory by this feature.

**Geometry and reference systems**
- [ ] AC-20: Given a geometry, then the view has its type (point, line, polygon, their multiples, or another) per element with the number of objects. Curves and lines both count as line. An empty geometry counts as empty.
- [ ] AC-21: Given the geometries of an element, then the view has every coordinate reference system that occurs, with its number of objects: for a GeoPackage from the table of reference systems and the header of each geometry, for GML from `srsName` on the geometry or an element around it. The forms `http://www.opengis.net/def/crs/EPSG/0/<code>` and `urn:ogc:def:crs:EPSG:<version>:<code>` name the same system. Everything else, or nothing at all, is offered as not recognised.

**One view**
- [ ] AC-22: Given the example of parks and trees from PROJ-4 as GML and as GeoPackage, when both are read, then the two views are equal in everything except names in the data, addresses, file names and the number of nested elements.
- [ ] AC-23: Given the same dataset, when it is read twice, also under another system language or time zone, then the views are equal, with every list in the same order.
- [ ] AC-24: Given several errors, then all of them are reported in one run, up to 100, in the form of PROJ-4 AC-19. A dataset with an error is not offered to a check; the check then answers as in PROJ-4 AC-21, with the limitation `DATASET_UNREADABLE` if the cause is a data file, and `DESCRIPTION_INVALID` if it is the description.

**Safety**
- [ ] AC-25: Given a GeoPackage, then it is opened read-only and immutable, without extensions, `ATTACH` or trusted schema, and only queries of this feature run. Content of binary columns other than the header of a geometry is never loaded.
- [ ] AC-26: Given a GML file with a document type declaration, then the result is `FILE_UNREADABLE`, and no entity is expanded. Given addresses in `schemaLocation`, `xlink:href`, `srsName` or an inclusion, then nothing is opened, shown with an address on a local test server that must receive no request.
- [ ] AC-27: Given elements nested deeper than 100, more than 100 attributes, names longer than 1,000 characters, a text longer than 16 MiB, more than 1,000 elements of an object type, or more than 10,000 distinct codes of an element, then the result is `LIMIT_EXCEEDED` naming the limit. Data exactly at a limit is read.
- [ ] AC-28: Given any error or hint, then it contains names, numbers and addresses only, never a value or code from the data.

**Size**
- [ ] AC-29: Given a dataset of 100,000 objects with 10 elements each, a code, a composed identifier and a linked value, once as GeoPackage and once as GML, when it is read in a Java process with 256 MiB of heap on the CI runner, then it succeeds within 60 s each (measured around the reading, median of 3 runs). The data is generated at test time.
- [ ] AC-30: Given more than 100,000 described objects, then reading stops with `TOO_MANY_OBJECTS`, and the message names the limit.
- [ ] AC-31: Given a check is interrupted, for example at its time limit, then reading stops within 5 s, and no file stays open.

## Edge Cases
- EC-1: A described table or a GML collection without objects → valid; all numbers are 0, and the checks decide what that means.
- EC-2: A GeoPackage with a table that is not in `gpkg_contents` → ignored with the hint `OBJECT_TYPE_NOT_DESCRIBED`, without number. Tables of the GeoPackage itself and of SQLite are never mentioned.
- EC-3: A geometry whose header names another reference system than the table → the header counts, and both systems show up if objects differ.
- EC-4: The same object type in two GML files of a dataset → two entries of the description, each with its own numbers.
- EC-5: A property that occurs several times in an object → the object counts once; it has a value if one of them has. Every code is counted.
- EC-6: A GML object without `gml:id` → its address is `line:column`. It cannot be the target of a link.
- EC-7: Two objects with the same `gml:id` → both are read; a link to it gives `LINK_AMBIGUOUS` if the values differ.
- EC-8: `xsi:nil="true"` without `nilReason` → empty, without a reason.
- EC-9: GML in UTF-16 or ISO-8859-1 → read like UTF-8. An encoding that does not match the content → `FILE_UNREADABLE`.
- EC-10: A column with numbers used as codes → `1` and `1.0` are the same code only if the column is an integer.
- EC-11: Two columns whose names differ only in case → impossible in SQLite; the description is still matched exactly, so `Name` instead of `NAME` gives `COLUMN_NOT_FOUND`, and the message names the similar column.
- EC-12: A geometry inside a nested property of GML → belongs to the direct property that contains it.

## Load and limits
- **Expected load:** the example data with a few hundred objects; regional datasets of up to 100,000 objects; files of up to about 500 MB in GML.
- **Limits:** 100,000 objects per dataset (AC-30), 60 s and 256 MiB (AC-29), the sizes of AC-27.

## Technical Constraints
- SQLite comes from the engine (`docs/stack.md`, PROJ-3).
- No names of roads, INSPIRE or another data model in code or messages.

## Open Questions
- [ ] _none_

## Product Decisions
- **The direct property counts, nested parts are an option** (2027-01-01): a property in GML is then comparable to a column. Nested parts count when the description names them, also for nested properties of a model, because JSON, GeoParquet and GML all have them.
  - Rejected: every innermost part counts, because GML would always look worse than GeoPackage.
- **Empty with a reason is empty, but shown separately** (2027-01-01): honest about what users can work with, and fair to providers who say why.
  - Rejected: it counts as filled in, because a network without any road class could reach 100 %.
  - Rejected: leave these objects out, because the share would describe fewer objects than readers think.
- **Object types that the description does not mention are only a hint** (2027-01-01): leftover tables do not spoil a result. Elements of a described type that are not mentioned stay a gap (AC-9).
  - Rejected: they count as a gap. The price of the decision: a provider can leave out a whole table, and only the hint shows it.
- **Start and end of lines move to PROJ-11** (2027-01-01): only release 0.2 needs them, and its transformation needs the coordinates anyway.
- **A missing path in GML is no error** (2027-01-01): GML leaves out what is empty, so a typing error and an element that is never filled look the same. The hint names it.

## Accepted cost drivers
- AC-29 and AC-30, 100,000 objects (dominant): kept, because people will try real data after the webinar (2027-01-01).
  - Rejected: 10,000 objects, because real data would be turned away almost at once; 1 million, because it puts release 0.1 at risk (PROJ-18).
- AC-18, linked values (notable): kept with PROJ-4, because INSPIRE stores the road class on an object of its own (2027-01-01).
- AC-25 to AC-28, safe reading (notable): kept, because the files come from strangers; taken over from the engine and `off-checks-inspire-tn` (2027-01-01).
