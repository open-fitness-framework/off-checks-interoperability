package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/** The fixed codes of errors when a description is compared with the data, and of data files. */
public enum DataErrorCode {
  /** No table or object has the name of an object type. */
  SOURCE_NOT_FOUND,
  /** The description does not declare a prefix. */
  PREFIX_UNKNOWN,
  /** An object type is a view and not a table. */
  SOURCE_IS_VIEW,
  /** The path of an element has another form. */
  PATH_INVALID,
  /** A table does not have a column. */
  COLUMN_NOT_FOUND,
  /** A file is neither a GeoPackage nor GML 3.2. */
  FORMAT_NOT_SUPPORTED,
  /** A file cannot be read to its end. */
  FILE_UNREADABLE,
  /** A size limit is exceeded. */
  LIMIT_EXCEEDED,
  /** The dataset has too many objects. */
  TOO_MANY_OBJECTS
}
