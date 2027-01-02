package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** The sentences about errors, each with its code. A sentence says what is expected. */
enum DataRule implements FindingKind {
  TABLE(
      DataErrorCode.SOURCE_NOT_FOUND,
      "The name of a table is expected, exactly as in the data file; there is no table {name}."),
  TABLE_NOT_LISTED(
      DataErrorCode.SOURCE_NOT_FOUND,
      "A table is expected that gpkg_contents lists as features or attributes; {name} is not"
          + " listed there."),
  OBJECT(
      DataErrorCode.SOURCE_NOT_FOUND,
      "The name of an object's element is expected, with a prefix from namespaces; no object is"
          + " named {name}."),
  PREFIX(
      DataErrorCode.PREFIX_UNKNOWN,
      "A prefix that the member namespaces declares is expected, not {name}."),
  VIEW(
      DataErrorCode.SOURCE_IS_VIEW,
      "A table that holds its rows itself is expected; {name} is a view or a virtual table."),
  PATH(
      DataErrorCode.PATH_INVALID,
      "Element names with their prefixes are expected, separated by / and starting at the object;"
          + " only the last one may be an attribute, written as @prefix:name."),
  COLUMN(
      DataErrorCode.COLUMN_NOT_FOUND,
      "The name of a column of the table {name} is expected, exactly as in the data file."),
  COLUMN_SIMILAR(
      DataErrorCode.COLUMN_NOT_FOUND,
      "The name of a column of the table {name} is expected, exactly as in the data file; a"
          + " similar one is {name}."),
  FORMAT(
      DataErrorCode.FORMAT_NOT_SUPPORTED,
      "A GeoPackage or GML 3.2 is expected; the content of this file is neither."),
  UNREADABLE(
      DataErrorCode.FILE_UNREADABLE,
      "A complete file without damage is expected; this one cannot be read to its end."),
  NO_ROW_NUMBER(
      DataErrorCode.FILE_UNREADABLE,
      "A table whose rows have a number that SQLite gives is expected; this one offers none."),
  NOT_WELL_FORMED(
      DataErrorCode.FILE_UNREADABLE,
      "Well-formed XML is expected; from this position on it cannot be read."),
  ENCODING(
      DataErrorCode.FILE_UNREADABLE,
      "The encoding that the file states is expected, or UTF-8 if it states none; here it does not"
          + " fit the content."),
  DOCTYPE(
      DataErrorCode.FILE_UNREADABLE,
      "XML without a document type declaration is expected; for safety no other is read."),
  POSITION(
      DataErrorCode.FILE_UNREADABLE,
      "Complete positions of finite numbers are expected in a geometry; here they are not."),
  LIMIT_DEPTH(
      DataErrorCode.LIMIT_EXCEEDED,
      "At most 100 levels of elements inside each other are expected."),
  LIMIT_ATTRIBUTES(
      DataErrorCode.LIMIT_EXCEEDED, "At most 100 attributes are expected on an element."),
  LIMIT_NAME(DataErrorCode.LIMIT_EXCEEDED, "At most 1,000 characters are expected in a name."),
  LIMIT_TEXT(DataErrorCode.LIMIT_EXCEEDED, "At most 16 MiB are expected in a text."),
  LIMIT_OBJECT_TEXT(
      DataErrorCode.LIMIT_EXCEEDED,
      "At most 16 MiB are expected in all texts of an object that the description names."),
  LIMIT_GEOMETRY(
      DataErrorCode.LIMIT_EXCEEDED, "At most 16 MiB are expected in a geometry of a GeoPackage."),
  LIMIT_GEOMETRIES(
      DataErrorCode.LIMIT_EXCEEDED, "At most 100,000 geometries are expected in an object."),
  LIMIT_ELEMENTS(
      DataErrorCode.LIMIT_EXCEEDED, "At most 1,000 elements are expected in an object type."),
  LIMIT_NESTED(
      DataErrorCode.LIMIT_EXCEEDED,
      "At most 1,000 different nested elements are expected in an object type."),
  LIMIT_CODES(
      DataErrorCode.LIMIT_EXCEEDED, "At most 10,000 different codes are expected in an element."),
  LIMIT_TYPES(
      DataErrorCode.LIMIT_EXCEEDED,
      "At most 1,000 object types that the description does not mention are expected in a file."),
  LIMIT_LINKS(
      DataErrorCode.LIMIT_EXCEEDED,
      "At most 1,000,000 different links are expected in an object type."),
  TOO_MANY(
      DataErrorCode.TOO_MANY_OBJECTS,
      "At most 100,000 described objects are expected in a dataset.");

  private final DataErrorCode code;
  private final String message;

  DataRule(DataErrorCode code, String message) {
    this.code = code;
    this.message = message;
  }

  @Override
  public String code() {
    return code.name();
  }

  @Override
  public String message() {
    return message;
  }
}
