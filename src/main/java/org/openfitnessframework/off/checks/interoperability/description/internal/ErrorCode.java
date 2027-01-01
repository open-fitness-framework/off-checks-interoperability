package org.openfitnessframework.off.checks.interoperability.description.internal;

/** The fixed codes of mistakes in dataset descriptions and model files. */
public enum ErrorCode {
  /** No dataset has a description. */
  DESCRIPTION_MISSING,
  /** A dataset lies inside another one. */
  DESCRIPTION_NESTED,
  /** A path is not relative, clean and with {@code /}. */
  FILE_PATH_INVALID,
  /** A named file is not in the snapshot. */
  FILE_NOT_FOUND,
  /** The file is not UTF-8. */
  ENCODING_INVALID,
  /** The file is not JSON. */
  SYNTAX_INVALID,
  /** A member occurs twice. */
  MEMBER_DUPLICATE,
  /** The format does not know a member. */
  MEMBER_UNKNOWN,
  /** A required member is missing. */
  MEMBER_MISSING,
  /** A value has the wrong type or form. */
  VALUE_INVALID,
  /** The description has another format. */
  FORMAT_UNKNOWN,
  /** The reference system is not written as an address of the EPSG register. */
  CRS_INVALID,
  /** Two entries have the same file and source. */
  OBJECT_TYPE_DUPLICATE,
  /** There are places for properties, but no model. */
  MODEL_MISSING,
  /** The model does not have the property. */
  PROPERTY_UNKNOWN,
  /** Several names have no separator. */
  SEPARATOR_MISSING,
  /** Something that is no identifier has a prefix. */
  PREFIX_NOT_ALLOWED,
  /** A linked value is linked again. */
  LINK_TOO_DEEP,
  /** The model does not list the code. */
  CODE_UNKNOWN,
  /** An element is both located and explained as an addition. */
  ELEMENT_DUPLICATE,
  /** A rule of OGC Schemas is broken. */
  MODEL_INVALID,
  /** A model refers to another schema. */
  REFERENCE_NOT_ALLOWED,
  /** A size limit is exceeded. */
  LIMIT_EXCEEDED
}
