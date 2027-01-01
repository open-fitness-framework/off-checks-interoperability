package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;

/** Files with exactly one mistake each, for the reader and for the published schema. */
final class Mistakes {

  /**
   * One mistake.
   *
   * @param code the code of the error
   * @param place the JSON Pointer, or {@code line:column}
   * @param inModel whether the mistake is in the model file
   * @param schema whether the published schema can express it
   * @param old the text of {@link TestData#FULL} or {@link TestData#MODEL} to replace
   * @param with the mistake
   */
  record Mistake(
      ErrorCode code, String place, boolean inModel, boolean schema, String old, String with) {
    @Override
    public String toString() {
      return code + " at " + place + ": " + (with.length() > 60 ? with.substring(0, 60) : with);
    }

    String description() {
      return inModel ? TestData.FULL : TestData.replace(TestData.FULL, old, with);
    }

    String model() {
      return inModel ? TestData.replace(TestData.MODEL, old, with) : TestData.MODEL;
    }
  }

  private static final String T = "/objectTypes/0";
  private static final String P = "/objectTypes/0/properties";
  private static final String A = "/objectTypes/0/additions/SPONSOR";
  private static final String ADDITION = "{ \"title\": \"Sponsor\", \"type\": \"string\" }";

  private Mistakes() {}

  /** A mistake in the description that the schema can express. */
  private static Mistake d(ErrorCode code, String place, String old, String with) {
    return new Mistake(code, place, false, true, old, with);
  }

  /** A mistake in the description that only the reader finds. */
  private static Mistake r(ErrorCode code, String place, String old, String with) {
    return new Mistake(code, place, false, false, old, with);
  }

  /** A mistake in the model file. */
  private static Mistake m(ErrorCode code, String place, String old, String with) {
    return new Mistake(code, place, true, false, old, with);
  }

  static List<Mistake> all() {
    return List.of(
        // files
        d(
            ErrorCode.FILE_PATH_INVALID,
            T + "/file",
            "\"a.gpkg\",\n      \"source\": \"tree\"",
            "\"/a.gpkg\",\n      \"source\": \"tree\""),
        d(ErrorCode.FILE_PATH_INVALID, T + "/model", "\"tree.json\"", "\"../tree.json\""),
        d(ErrorCode.FILE_PATH_INVALID, T + "/model", "\"tree.json\"", "\"./tree.json\""),
        d(ErrorCode.FILE_PATH_INVALID, T + "/model", "\"tree.json\"", "\"m\\\\tree.json\""),
        d(ErrorCode.FILE_PATH_INVALID, T + "/model", "\"tree.json\"", "\"m//tree.json\""),
        d(ErrorCode.FILE_PATH_INVALID, T + "/model", "\"tree.json\"", "\"\""),
        r(ErrorCode.FILE_NOT_FOUND, T + "/model", "\"tree.json\"", "\"Tree.json\""),
        r(
            ErrorCode.FILE_NOT_FOUND,
            P + "/state/linked/file",
            "\"a.gpkg\", \"source\": \"visit\"",
            "\"b.gpkg\", \"source\": \"visit\""),
        // members and values
        d(ErrorCode.MEMBER_MISSING, "", "\"title\": \"Trees\",", ""),
        d(ErrorCode.MEMBER_MISSING, "", "\"language\": \"en\",", ""),
        d(ErrorCode.MEMBER_MISSING, T, "\"source\": \"tree\",", ""),
        d(ErrorCode.MEMBER_MISSING, P + "/state/linked", ", \"via\": \"TREE\"", ""),
        d(ErrorCode.MEMBER_UNKNOWN, "/titel", "\"crs\"", "\"titel\": \"x\", \"crs\""),
        d(ErrorCode.MEMBER_UNKNOWN, T + "/sauce", "\"model\"", "\"sauce\": \"x\", \"model\""),
        d(ErrorCode.MEMBER_UNKNOWN, P + "/id/form", "\"separator\"", "\"form\": 1, \"separator\""),
        d(ErrorCode.MEMBER_UNKNOWN, P + "/state/linked/too", "\"via\"", "\"too\": 1, \"via\""),
        d(ErrorCode.VALUE_INVALID, P + "/state/linked/to", "\"via\"", "\"to\": 1, \"via\""),
        d(ErrorCode.VALUE_INVALID, P + "/state/linked/to", "\"via\"", "\"to\": \"\", \"via\""),
        d(ErrorCode.VALUE_INVALID, P + "/state/linked/to", "\"via\"", "\"to\": [\"A\"], \"via\""),
        d(ErrorCode.VALUE_INVALID, P + "/state/linked/via", "\"via\": \"TREE\"", "\"via\": \"\""),
        d(ErrorCode.VALUE_INVALID, P + "/state/linked/via", "\"via\": \"TREE\"", "\"via\": []"),
        d(
            ErrorCode.VALUE_INVALID,
            P + "/state/linked/via",
            "\"via\": \"TREE\"",
            "\"via\": [\"A\", \"B\", \"C\", \"D\", \"E\", \"F\"]"),
        d(
            ErrorCode.VALUE_INVALID,
            P + "/state/linked/via/1",
            "\"via\": \"TREE\"",
            "\"via\": [\"TREE\", \"\"]"),
        d(ErrorCode.VALUE_INVALID, "/title", "\"Trees\"", "7"),
        d(ErrorCode.VALUE_INVALID, "/title", "\"Trees\"", "null"),
        d(ErrorCode.VALUE_INVALID, "/language", "\"en\"", "\"en_GB\""),
        d(ErrorCode.VALUE_INVALID, "/language", "\"en\"", "\"English\""),
        d(ErrorCode.VALUE_INVALID, "/namespaces", "{ \"t\": \"https://example.org/t\" }", "[]"),
        d(ErrorCode.VALUE_INVALID, "/namespaces/t:", "\"t\":", "\"t:\":"),
        d(ErrorCode.VALUE_INVALID, "/namespaces/t", "\"https://example.org/t\"", "\" \""),
        d(ErrorCode.VALUE_INVALID, T + "/source", "\"tree\"", "\"\""),
        d(
            ErrorCode.VALUE_INVALID,
            T + "/additions",
            "{\n        \"SPONSOR\": " + ADDITION + "\n      }",
            "[]"),
        d(ErrorCode.VALUE_INVALID, P + "/id/from", "[\"A\", \"B\"]", "[\"A\"]"),
        d(
            ErrorCode.VALUE_INVALID,
            P + "/id/from",
            "[\"A\", \"B\"]",
            "[\"A\", \"B\", \"C\", \"D\", \"E\", \"F\"]"),
        d(ErrorCode.VALUE_INVALID, P + "/id/from/1", "[\"A\", \"B\"]", "[\"A\", 2]"),
        d(ErrorCode.VALUE_INVALID, P + "/id/separator", "\"/\"", "0"),
        d(
            ErrorCode.VALUE_INVALID,
            P + "/address~1street",
            "{ \"from\": \"STREET\" }",
            "\"STREET\""),
        d(ErrorCode.VALUE_INVALID, P + "/species/codes/QX7", "\"oak\"", "true"),
        r(ErrorCode.VALUE_INVALID, P + "/species/codes/QX7", "\"oak\"", "1"),
        // the description itself
        d(ErrorCode.FORMAT_UNKNOWN, "/format", "description/0.1", "description/0.2"),
        d(
            ErrorCode.CRS_INVALID,
            "/crs",
            "http://www.opengis.net/def/crs/EPSG/0/25832",
            "EPSG:25832"),
        d(
            ErrorCode.CRS_INVALID,
            "/crs",
            "\"http://www.opengis.net/def/crs/EPSG/0/25832\"",
            "25832"),
        d(ErrorCode.CRS_INVALID, "/crs", "EPSG/0/25832", "EPSG/0/"),
        r(
            ErrorCode.OBJECT_TYPE_DUPLICATE,
            "/objectTypes/1",
            "\"objectTypes\": [",
            "\"objectTypes\": [ { \"file\": \"a.gpkg\", \"source\": \"tree\" },"),
        d(ErrorCode.MODEL_MISSING, P, "\"model\": \"tree.json\",", ""),
        r(ErrorCode.PROPERTY_UNKNOWN, P + "/spezies", "\"species\"", "\"spezies\""),
        r(ErrorCode.PROPERTY_UNKNOWN, P + "/address~1road", "address/street", "address/road"),
        r(ErrorCode.PROPERTY_UNKNOWN, P + "/street", "address/street", "street"),
        d(ErrorCode.SEPARATOR_MISSING, P + "/id", ", \"separator\": \"/\"", ""),
        d(
            ErrorCode.LINK_TOO_DEEP,
            P + "/state/linked/linked",
            "\"via\": \"TREE\"",
            "\"via\": \"TREE\", \"linked\": {}"),
        r(ErrorCode.CODE_UNKNOWN, P + "/species/codes/QX7", "\"oak\"", "\"elm\""),
        r(ErrorCode.CODE_UNKNOWN, P + "/state/codes/good", "\"good\": 1", "\"good\": 7"),
        r(ErrorCode.ELEMENT_DUPLICATE, T + "/additions/B", "\"SPONSOR\"", "\"B\""),
        // prefixes of identifiers
        d(
            ErrorCode.VALUE_INVALID,
            P + "/id/prefix",
            "\"separator\": \"/\"",
            "\"separator\": \"/\", \"prefix\": \"\""),
        d(
            ErrorCode.VALUE_INVALID,
            P + "/id/prefix",
            "\"separator\": \"/\"",
            "\"separator\": \"/\", \"prefix\": 7"),
        d(
            ErrorCode.VALUE_INVALID,
            P + "/id/prefix",
            "\"separator\": \"/\"",
            "\"separator\": \"/\", \"prefix\": \"" + "x".repeat(201) + "\""),
        d(
            ErrorCode.VALUE_INVALID,
            A + "/prefix",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"x-ogc-role\": \"id\", \"prefix\": \"\""),
        d(
            ErrorCode.VALUE_INVALID,
            A + "/prefix",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"x-ogc-role\": \"id\", \"prefix\": null"),
        r(
            ErrorCode.PREFIX_NOT_ALLOWED,
            P + "/address~1street/prefix",
            "\"from\": \"STREET\"",
            "\"from\": \"STREET\", \"prefix\": \"x\""),
        d(
            ErrorCode.PREFIX_NOT_ALLOWED,
            A + "/prefix",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"prefix\": \"x\""),
        d(
            ErrorCode.PREFIX_NOT_ALLOWED,
            A + "/prefix",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"x-ogc-role\": \"reference\", \"prefix\": \"x\""),
        d(
            ErrorCode.MODEL_INVALID,
            A + "/x-ogc-role",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"x-ogc-role\": 1, \"prefix\": \"x\""),
        // text
        r(ErrorCode.SYNTAX_INVALID, "4:3", "\"language\": \"en\",", "language: en,"),
        r(ErrorCode.MEMBER_DUPLICATE, "/title", "\"crs\"", "\"title\": \"x\", \"crs\""),
        r(
            ErrorCode.LIMIT_EXCEEDED,
            "/x" + "/0".repeat(63),
            "\"crs\"",
            "\"x\": " + "[".repeat(64) + "]".repeat(64) + ", \"crs\""),
        // additions follow the rules of a model
        d(ErrorCode.MODEL_INVALID, A, ", \"type\": \"string\"", ""),
        d(ErrorCode.MODEL_INVALID, A, ADDITION, "\"Sponsor\""),
        d(ErrorCode.MODEL_INVALID, A + "/type", "\"type\": \"string\"", "\"type\": \"text\""),
        d(
            ErrorCode.MODEL_INVALID,
            A + "/type",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"format\": \"geometry-point\""),
        d(ErrorCode.MODEL_INVALID, A + "/title", "\"Sponsor\"", "1"),
        d(
            ErrorCode.MODEL_INVALID,
            A + "/x-ogc-definition",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"x-ogc-definition\": \"a sponsor\""),
        d(
            ErrorCode.REFERENCE_NOT_ALLOWED,
            A + "/$ref",
            "\"type\": \"string\"",
            "\"type\": \"string\", \"$ref\": \"tree.json\""),
        // model files
        m(ErrorCode.SYNTAX_INVALID, "5:3", "\"title\": \"Tree\",", "\"title\": \"Tree\""),
        m(
            ErrorCode.MEMBER_DUPLICATE,
            "/type",
            "\"type\": \"object\",\n  \"required\"",
            "\"type\": \"object\", \"type\": \"object\",\n  \"required\""),
        m(ErrorCode.MODEL_INVALID, "/$schema", "2020-12", "2019-09"),
        m(
            ErrorCode.MODEL_INVALID,
            "",
            "\"$schema\": \"https://json-schema.org/draft/2020-12/schema\",",
            ""),
        m(ErrorCode.MODEL_INVALID, "/$id", "https://example.org/models/tree", "urn:example:tree"),
        m(ErrorCode.MODEL_INVALID, "", "\"$id\": \"https://example.org/models/tree\",", ""),
        m(
            ErrorCode.MODEL_INVALID,
            "/type",
            "\"type\": \"object\",\n  \"required\"",
            "\"type\": \"array\",\n  \"required\""),
        m(ErrorCode.MODEL_INVALID, "/required", "[\"id\"]", "true"),
        m(ErrorCode.MODEL_INVALID, "/required/0", "[\"id\"]", "[1]"),
        m(ErrorCode.MODEL_INVALID, "/title", "\"Tree\"", "{}"),
        m(
            ErrorCode.MODEL_INVALID,
            "/x-off-language",
            "\"title\": \"Tree\"",
            "\"title\": \"Tree\", \"x-off-language\": \"English\""),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/state",
            "{ \"type\": \"integer\", \"enum\": [1, 2] }",
            "{ \"enum\": [1, 2] }"),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/state",
            "{ \"type\": \"integer\", \"enum\": [1, 2] }",
            "true"),
        m(ErrorCode.MODEL_INVALID, "/properties/state/enum", "[1, 2]", "1"),
        m(ErrorCode.MODEL_INVALID, "/properties/state/enum/0", "[1, 2]", "[{}, 2]"),
        m(ErrorCode.MODEL_INVALID, "/properties/state/type", "\"integer\"", "[]"),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/state/x-ogc-nullValues",
            "\"integer\"",
            "\"integer\", \"x-ogc-nullValues\": 0"),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/state/x-ogc-nullValues/0",
            "\"integer\"",
            "\"integer\", \"x-ogc-nullValues\": [[]]"),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/place/type",
            "\"geometry-point\"",
            "\"geometry-point\", \"type\": \"object\""),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/place/x-ogc-role",
            "\"geometry-point\"",
            "\"geometry-point\", \"x-ogc-role\": \"id\""),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/id/type",
            "\"string\", \"x-ogc-role\"",
            "\"number\", \"x-ogc-role\""),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/species/x-ogc-codelistUri",
            "\"https://example.org/trees\"",
            "\"list of trees\""),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/address/properties",
            "{ \"street\": { \"title\": \"Street\", \"type\": \"string\" } }",
            "[]"),
        m(
            ErrorCode.MODEL_INVALID,
            "/properties/address/properties/street",
            ", \"type\": \"string\" } }",
            " } }"),
        m(
            ErrorCode.REFERENCE_NOT_ALLOWED,
            "/properties/address/$ref",
            "\"type\": \"object\",\n      \"properties\": { \"street\": { \"title\": \"Street\", \"type\": \"string\" } }",
            "\"$ref\": \"https://example.org/address\""),
        m(
            ErrorCode.REFERENCE_NOT_ALLOWED,
            "/$defs/x/$ref",
            "\"title\": \"Tree\"",
            "\"title\": \"Tree\", \"$defs\": { \"x\": { \"$ref\": \"#\" } }"));
  }
}
