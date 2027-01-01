package org.openfitnessframework.off.checks.interoperability.description.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingKind;

/** The sentences about mistakes, each with its code. A sentence says what is expected. */
enum Rule implements FindingKind {
  NO_DESCRIPTION(
      ErrorCode.DESCRIPTION_MISSING,
      "A file named exactly dataset-description.json is expected in the folder of the dataset."),
  NO_DESCRIPTION_BUT_SIMILAR(
      ErrorCode.DESCRIPTION_MISSING,
      "A file named exactly dataset-description.json is expected in the folder of the dataset; the"
          + " file {name} has only a similar name."),
  NO_DESCRIPTION_IN_SINGLE_FILE(
      ErrorCode.DESCRIPTION_MISSING,
      "A folder with the data and a file named exactly dataset-description.json is expected, not a"
          + " single file."),
  NESTED(
      ErrorCode.DESCRIPTION_NESTED,
      "Datasets are expected side by side, but the folder {name} lies inside the dataset {name}."),
  PATH(
      ErrorCode.FILE_PATH_INVALID,
      "A path relative to the folder of the description is expected, with / and without . or .."
          + " segments, not {name}."),
  NOT_FOUND(
      ErrorCode.FILE_NOT_FOUND,
      "The path of a file of the snapshot is expected, relative to the folder of the description;"
          + " there is no file {name}."),
  ENCODING(ErrorCode.ENCODING_INVALID, "Text in the encoding UTF-8 is expected."),
  SYNTAX(
      ErrorCode.SYNTAX_INVALID, "Valid JSON is expected; from this position on it cannot be read."),
  DUPLICATE_MEMBER(ErrorCode.MEMBER_DUPLICATE, "Every member is expected only once in its object."),
  UNKNOWN_MEMBER(
      ErrorCode.MEMBER_UNKNOWN, "Only members of the format are expected; this one is not known."),
  MISSING_MEMBER(ErrorCode.MEMBER_MISSING, "The required member {name} is expected here."),
  OBJECT(ErrorCode.VALUE_INVALID, "A JSON object is expected here."),
  TEXT(ErrorCode.VALUE_INVALID, "A text in double quotes is expected here."),
  NAME(ErrorCode.VALUE_INVALID, "A text that is not empty is expected here."),
  LANGUAGE(
      ErrorCode.VALUE_INVALID, "A language tag of BCP 47 is expected, for example de or en-GB."),
  OBJECT_TYPES(ErrorCode.VALUE_INVALID, "A list with at least one object type is expected here."),
  PREFIX(
      ErrorCode.VALUE_INVALID,
      "A prefix without spaces, colon or slash is expected as the name of this member."),
  FROM(ErrorCode.VALUE_INVALID, "One name or path, or a list of two to five, is expected here."),
  VIA(ErrorCode.VALUE_INVALID, "One name or path, or a list of one to five, is expected here."),
  CODE(
      ErrorCode.VALUE_INVALID,
      "A code of the model is expected here, as a text or, if its codes are numbers, as a number."),
  FORMAT(
      ErrorCode.FORMAT_UNKNOWN,
      "The value https://open-fitness-framework.org/formats/dataset-description/0.1 is expected."),
  CRS(
      ErrorCode.CRS_INVALID,
      "An address of the form http://www.opengis.net/def/crs/EPSG/0/<code> is expected."),
  SAME_OBJECT_TYPE(
      ErrorCode.OBJECT_TYPE_DUPLICATE,
      "One entry per file and source is expected; {pointer} already has the same."),
  NO_MODEL(
      ErrorCode.MODEL_MISSING,
      "The member model is expected beside properties, with a model file."),
  UNKNOWN_PROPERTY(
      ErrorCode.PROPERTY_UNKNOWN,
      "The name of a property of the model is expected, or the path of a nested one with /."),
  NO_SEPARATOR(
      ErrorCode.SEPARATOR_MISSING, "The member separator is expected beside a list in from."),
  ID_PREFIX(ErrorCode.VALUE_INVALID, "A text of 1 to 200 characters is expected as the prefix."),
  PREFIX_WITHOUT_ID(
      ErrorCode.PREFIX_NOT_ALLOWED,
      "The member prefix is expected only for an identifier, which has the role id."),
  LINK_IN_LINK(
      ErrorCode.LINK_TOO_DEEP, "Only one link is expected; a linked object cannot link again."),
  UNKNOWN_CODE(ErrorCode.CODE_UNKNOWN, "A code that the model lists is expected here."),
  SAME_ELEMENT(
      ErrorCode.ELEMENT_DUPLICATE,
      "An element is expected either in properties or in additions; {pointer} already names it."),
  MODEL_OBJECT(ErrorCode.MODEL_INVALID, "A JSON object is expected here in a schema."),
  MODEL_LIST(ErrorCode.MODEL_INVALID, "A list is expected here in a schema."),
  MODEL_TEXT(ErrorCode.MODEL_INVALID, "A text in double quotes is expected here in a schema."),
  MODEL_VALUE(ErrorCode.MODEL_INVALID, "A text or a number is expected here in a schema."),
  MODEL_LANGUAGE(
      ErrorCode.MODEL_INVALID, "A language tag of BCP 47 is expected, for example de or en-GB."),
  MODEL_SCHEMA(
      ErrorCode.MODEL_INVALID,
      "The member $schema with https://json-schema.org/draft/2020-12/schema is expected."),
  MODEL_ID(
      ErrorCode.MODEL_INVALID, "The member $id with an address that begins with http is expected."),
  MODEL_TYPE(ErrorCode.MODEL_INVALID, "The member type with the value object is expected."),
  PROPERTY_TYPE_MISSING(
      ErrorCode.MODEL_INVALID,
      "The member type is expected in every property, except in a geometry."),
  PROPERTY_TYPE(
      ErrorCode.MODEL_INVALID,
      "A type of JSON Schema is expected: string, number, integer, boolean, object or array."),
  GEOMETRY_WITH_TYPE(
      ErrorCode.MODEL_INVALID, "A geometry is expected to have a format, but no type."),
  SECOND_ID(
      ErrorCode.MODEL_INVALID, "The role id is expected for at most one property of a model file."),
  ID_TYPE(ErrorCode.MODEL_INVALID, "The type string or integer is expected for the role id."),
  MODEL_ADDRESS(
      ErrorCode.MODEL_INVALID, "An address such as https://example.org/name is expected here."),
  REFERENCE(
      ErrorCode.REFERENCE_NOT_ALLOWED,
      "The whole schema is expected in the file, without $ref; nothing else is opened."),
  LIMIT_BYTES(
      ErrorCode.LIMIT_EXCEEDED, "At most 1 MiB is expected for a description or model file."),
  LIMIT_JSON(
      ErrorCode.LIMIT_EXCEEDED,
      "At most 64 levels of nested JSON and 1,000 characters per number are expected."),
  LIMIT_OBJECT_TYPES(
      ErrorCode.LIMIT_EXCEEDED, "At most 200 object types are expected in a dataset."),
  LIMIT_PROPERTIES(
      ErrorCode.LIMIT_EXCEEDED,
      "At most 1,000 properties are expected in an object type, nested ones and additions"
          + " included."),
  LIMIT_NESTING(ErrorCode.LIMIT_EXCEEDED, "At most 10 levels of nested properties are expected."),
  LIMIT_CODES(ErrorCode.LIMIT_EXCEEDED, "At most 10,000 codes are expected in a property."),
  LIMIT_TEXT(
      ErrorCode.LIMIT_EXCEEDED,
      "At most 10,000 characters are expected in a title or description.");

  private final ErrorCode code;
  private final String message;

  Rule(ErrorCode code, String message) {
    this.code = code;
    this.message = message;
  }

  @Override
  public String code() {
    return code.name();
  }

  /** The code as a constant. */
  ErrorCode errorCode() {
    return code;
  }

  @Override
  public String message() {
    return message;
  }
}
