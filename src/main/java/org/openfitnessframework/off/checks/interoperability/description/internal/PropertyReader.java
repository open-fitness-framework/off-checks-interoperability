package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonBoolean;
import org.openfitnessframework.off.core.json.JsonNull;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;

/**
 * Reads properties in the form of OGC Schemas: those of a model file, and the additions of a
 * description. One reader counts the properties of one object type. Only a model is limited to one
 * identifier, and only additions have a prefix.
 */
final class PropertyReader {

  /** The most properties of an object type, nested ones and additions included. */
  static final int MAX_PROPERTIES = 1_000;

  /** The most levels of nested elements below a property. */
  static final int MAX_NESTING = 10;

  /** The most codes of a property. */
  static final int MAX_CODES = 10_000;

  private static final Set<String> TYPES =
      Set.of("string", "number", "integer", "boolean", "object", "array");
  private static final Set<String> TIME_ROLES =
      Set.of("primary-instant", "primary-interval-start", "primary-interval-end");

  /** Members whose value is data and no schema. */
  private static final Set<String> DATA =
      Set.of("const", "enum", "default", "examples", "x-ogc-nullValues");

  /** Members whose value has names of its own, each with a schema. */
  private static final Set<String> NAMED =
      Set.of("properties", "patternProperties", "$defs", "definitions", "dependentSchemas");

  private final Source source;
  private final Set<List<String>> unclear = new HashSet<>();
  private int count;
  private final boolean isModel;
  private boolean full;
  private boolean hasId;

  /**
   * A reader.
   *
   * @param source the file
   * @param count how many properties the object type already has
   * @param isModel whether it reads a model file, not additions
   */
  PropertyReader(Source source, int count, boolean isModel) {
    this.source = source;
    this.count = count;
    this.isModel = isModel;
  }

  int count() {
    return count;
  }

  /** Whether reading stopped at {@link #MAX_PROPERTIES}. */
  boolean isFull() {
    return full;
  }

  /** The paths of elements with an error, so that what depends on them causes no further error. */
  Set<List<String>> unclear() {
    return unclear;
  }

  /**
   * Reads the properties of an object, as far as the limits allow.
   *
   * @param all the names with their schemas
   * @param at the place of {@code all}
   * @param container the path of the object, empty for the object type
   * @param required the names the object must have
   */
  List<Element> all(JsonObject all, Node at, List<String> container, Set<String> required) {
    List<Element> elements = new ArrayList<>();
    Source.each(
        all,
        at,
        (name, value, node) -> {
          if (full) {
            return;
          }
          if (count == MAX_PROPERTIES) {
            full = true;
            source.error(Rule.LIMIT_PROPERTIES, at);
            return;
          }
          count++;
          List<String> path = new ArrayList<>(container);
          path.add(name);
          elements.add(element(path, value, node, required.contains(name)));
        });
    return elements;
  }

  private Element element(List<String> path, JsonValue value, Node at, boolean required) {
    JsonObject schema = source.object(value, at, Rule.MODEL_OBJECT);
    boolean isReference = schema != null && schema.members().containsKey("$ref");
    if (schema == null || isReference) {
      unclear.add(path);
      return unknown(path, required);
    }
    Optional<String> format = source.filled(schema, "format", at, Rule.MODEL_TEXT);
    boolean isGeometry = format.filter(f -> f.startsWith("geometry-")).isPresent();
    String type = type(schema, at, isGeometry, path);
    Optional<String> role = source.filled(schema, "x-ogc-role", at, Rule.MODEL_TEXT);
    if (role.filter("id"::equals).isPresent()) {
      identifier(schema, at, type, path);
    }
    Optional<String> prefix = isModel ? Optional.empty() : prefix(schema, at, role);
    Optional<String> unit = source.filled(schema, "x-ogc-unit", at, Rule.MODEL_TEXT);
    Optional<CodeList> codes = codes(schema, at, path);
    return new Element(
        path,
        kind(type, format, role, unit, codes),
        source.explanation(schema, "title", at, Rule.MODEL_TEXT),
        source.explanation(schema, "description", at, Rule.MODEL_TEXT),
        Optional.ofNullable(type),
        format,
        required,
        role,
        unit,
        source.filled(schema, "x-ogc-unitLang", at, Rule.MODEL_TEXT),
        address(schema, "x-ogc-definition", at),
        codes,
        prefix,
        nullValues(schema, at),
        source.filled(schema, "x-ogc-collectionId", at, Rule.MODEL_TEXT),
        parts(schema, at, type, path));
  }

  private static Element unknown(List<String> path, boolean required) {
    Optional<String> none = Optional.empty();
    return new Element(
        path,
        Kind.UNNAMED,
        none,
        none,
        none,
        none,
        required,
        none,
        none,
        none,
        none,
        Optional.empty(),
        none,
        List.of(),
        none,
        List.of());
  }

  /** The type; of a list of types the first one that is not {@code null}. */
  private @Nullable String type(JsonObject schema, Node at, boolean isGeometry, List<String> path) {
    JsonValue value = schema.members().get("type");
    if (value == null) {
      if (!isGeometry) {
        unclear.add(path);
        source.error(Rule.PROPERTY_TYPE_MISSING, at);
      }
      return null;
    }
    if (isGeometry) {
      source.error(Rule.GEOMETRY_WITH_TYPE, at.member(schema, "type"));
      return null;
    }
    List<JsonValue> names = value instanceof JsonArray list ? list.elements() : List.of(value);
    String first = null;
    boolean valid = !names.isEmpty();
    for (JsonValue name : names) {
      if (name instanceof JsonString s && TYPES.contains(s.value())) {
        first = first == null ? s.value() : first;
      } else if (!(name instanceof JsonString s && s.value().equals("null"))) {
        valid = false;
      }
    }
    if (!valid) {
      unclear.add(path);
      source.error(Rule.PROPERTY_TYPE, at.member(schema, "type"));
      return null;
    }
    return first == null ? "null" : first;
  }

  private void identifier(JsonObject schema, Node at, @Nullable String type, List<String> path) {
    if (isModel && hasId) {
      source.error(Rule.SECOND_ID, at.member(schema, "x-ogc-role"));
      return;
    }
    hasId = true;
    if (!unclear.contains(path) && !"string".equals(type) && !"integer".equals(type)) {
      source.error(
          Rule.ID_TYPE, schema.members().containsKey("type") ? at.member(schema, "type") : at);
    }
  }

  private Optional<String> prefix(JsonObject schema, Node at, Optional<String> role) {
    if (role.filter("id"::equals).isPresent()) {
      return source.prefix(schema, at);
    }
    // a role that is no text has an error of its own
    JsonValue written = schema.members().get("x-ogc-role");
    if (schema.members().containsKey(Source.PREFIX)
        && (written == null || written instanceof JsonString)) {
      source.error(Rule.PREFIX_WITHOUT_ID, at.member(schema, Source.PREFIX));
    }
    return Optional.empty();
  }

  private static Kind kind(
      @Nullable String type,
      Optional<String> format,
      Optional<String> role,
      Optional<String> unit,
      Optional<CodeList> codes) {
    if (role.filter("id"::equals).isPresent()) {
      return Kind.IDENTIFIER;
    }
    if (format.filter(f -> f.startsWith("geometry-")).isPresent()) {
      return Kind.GEOMETRY;
    }
    if (role.filter("reference"::equals).isPresent()) {
      return Kind.RELATION;
    }
    if (codes.isPresent()) {
      return Kind.CODE;
    }
    if (unit.isPresent() && ("number".equals(type) || "integer".equals(type))) {
      return Kind.MEASUREMENT;
    }
    if (format.filter(f -> f.equals("date") || f.equals("date-time")).isPresent()
        || role.filter(TIME_ROLES::contains).isPresent()) {
      return Kind.TIME;
    }
    return "string".equals(type) || "boolean".equals(type) ? Kind.TEXT : Kind.UNNAMED;
  }

  private Optional<String> address(JsonObject schema, String name, Node at) {
    Optional<String> address = source.filled(schema, name, at, Rule.MODEL_TEXT);
    if (address.isPresent() && !Addresses.isAddress(address.get())) {
      source.error(Rule.MODEL_ADDRESS, at.member(schema, name));
    }
    return address;
  }

  private List<String> nullValues(JsonObject schema, Node at) {
    JsonArray list = list(schema, "x-ogc-nullValues", at);
    if (list == null) {
      return List.of();
    }
    List<String> values = new ArrayList<>();
    for (int i = 0; i < list.elements().size(); i++) {
      String value = value(list.elements().get(i));
      if (value == null) {
        source.error(Rule.MODEL_VALUE, at.member(schema, "x-ogc-nullValues").element(i));
      } else {
        values.add(value);
      }
    }
    return values;
  }

  private @Nullable JsonArray list(JsonObject schema, String name, Node at) {
    JsonValue value = schema.members().get(name);
    if (value == null || value instanceof JsonArray) {
      return (JsonArray) value;
    }
    source.error(Rule.MODEL_LIST, at.member(schema, name));
    return null;
  }

  /** A code or another single value as a text, or {@code null} if it is neither text nor number. */
  private static @Nullable String value(JsonValue value) {
    return switch (value) {
      case JsonString s -> s.value();
      case JsonNumber n -> Codes.number(n);
      case JsonBoolean b -> Boolean.toString(b.value());
      default -> null;
    };
  }

  /** Codes as {@code oneOf} with {@code const}, as {@code enum}, or only the address of a list. */
  private Optional<CodeList> codes(JsonObject schema, Node at, List<String> path) {
    Map<String, CodeList.Code> codes = new LinkedHashMap<>();
    JsonArray oneOf = list(schema, "oneOf", at);
    boolean isList = oneOf != null && explained(schema, oneOf, at, path, codes);
    JsonArray plain = list(schema, "enum", at);
    if (plain != null) {
      isList = true;
      listed(plain, at.member(schema, "enum"), path, codes);
    }
    if ((schema.members().containsKey("oneOf") && oneOf == null)
        || (schema.members().containsKey("enum") && plain == null)) {
      unclear.add(path);
    }
    Optional<String> vocabulary = address(schema, "x-ogc-codelistUri", at);
    if (vocabulary.isPresent() && !Addresses.isAddress(vocabulary.get())) {
      unclear.add(path);
    }
    return isList || vocabulary.isPresent()
        ? Optional.of(new CodeList(List.copyOf(codes.values()), vocabulary))
        : Optional.empty();
  }

  /** Reads the entries with a {@code const}; others are ordinary JSON Schema and are ignored. */
  private boolean explained(
      JsonObject schema,
      JsonArray oneOf,
      Node at,
      List<String> path,
      Map<String, CodeList.Code> codes) {
    Node list = at.member(schema, "oneOf");
    if (oneOf.elements().size() > MAX_CODES) {
      tooManyCodes(list, path);
      return true;
    }
    boolean found = false;
    for (int i = 0; i < oneOf.elements().size(); i++) {
      if (!(oneOf.elements().get(i) instanceof JsonObject entry)
          || !entry.members().containsKey("const")) {
        continue;
      }
      found = true;
      Node node = list.element(i);
      String value = code(entry.members().get("const"), node.member(entry, "const"), path);
      Optional<String> title = source.explanation(entry, "title", node, Rule.MODEL_TEXT);
      Optional<String> text = source.explanation(entry, "description", node, Rule.MODEL_TEXT);
      if (value != null) {
        codes.putIfAbsent(value, new CodeList.Code(value, title, text));
      }
    }
    return found;
  }

  private void listed(
      JsonArray plain, Node at, List<String> path, Map<String, CodeList.Code> codes) {
    if (plain.elements().size() > MAX_CODES) {
      tooManyCodes(at, path);
      return;
    }
    for (int i = 0; i < plain.elements().size(); i++) {
      String value = code(plain.elements().get(i), at.element(i), path);
      if (value != null) {
        codes.putIfAbsent(value, new CodeList.Code(value, Optional.empty(), Optional.empty()));
      }
    }
    if (codes.size() > MAX_CODES) {
      tooManyCodes(at, path);
    }
  }

  private void tooManyCodes(Node at, List<String> path) {
    unclear.add(path);
    source.error(Rule.LIMIT_CODES, at);
  }

  /** A code; {@code null} as a code only says that the value may be missing. */
  private @Nullable String code(@Nullable JsonValue json, Node at, List<String> path) {
    if (json == null || json instanceof JsonNull) {
      return null;
    }
    String value = value(json);
    if (value == null) {
      unclear.add(path);
      source.error(Rule.MODEL_VALUE, at);
    }
    return value;
  }

  /** The properties of an object, or of the objects in a list. */
  private List<Element> parts(
      JsonObject schema, Node at, @Nullable String type, List<String> path) {
    JsonObject object = schema;
    Node node = at;
    if ("array".equals(type)) {
      JsonValue items = schema.members().get("items");
      if (!(items instanceof JsonObject o)) {
        return List.of();
      }
      object = o;
      node = at.member(schema, "items");
      if (o.members().containsKey("$ref")) {
        unclear.add(path);
      }
      if (!isObject(o)) {
        return List.of();
      }
    } else if (!"object".equals(type)) {
      return List.of();
    }
    JsonValue properties = object.members().get("properties");
    if (properties == null) {
      return List.of();
    }
    Node place = node.member(object, "properties");
    JsonObject nested = source.object(properties, place, Rule.MODEL_OBJECT);
    if (nested == null) {
      unclear.add(path);
      return List.of();
    }
    if (path.size() > MAX_NESTING && !nested.members().isEmpty()) {
      unclear.add(path);
      source.error(Rule.LIMIT_NESTING, place);
      return List.of();
    }
    return all(nested, place, path, required(object, node));
  }

  private static boolean isObject(JsonObject items) {
    JsonValue type = items.members().get("type");
    JsonString object = new JsonString("object");
    return object.equals(type)
        || (type instanceof JsonArray list && list.elements().contains(object));
  }

  /** The names in {@code required}. */
  Set<String> required(JsonObject schema, Node at) {
    JsonArray list = list(schema, "required", at);
    Set<String> names = new HashSet<>();
    if (list != null) {
      for (int i = 0; i < list.elements().size(); i++) {
        if (list.elements().get(i) instanceof JsonString name) {
          names.add(name.value());
        } else {
          source.error(Rule.MODEL_TEXT, at.member(schema, "required").element(i));
        }
      }
    }
    return names;
  }

  /**
   * Reports every {@code $ref} in a schema. A property may have this name; that is no reference.
   */
  static void references(Source source, JsonValue value, Node at) {
    switch (value) {
      case JsonObject schema ->
          Source.each(
              schema,
              at,
              (name, member, node) -> {
                if (name.equals("$ref")) {
                  source.error(Rule.REFERENCE, node);
                } else if (NAMED.contains(name) && member instanceof JsonObject named) {
                  Source.each(named, node, (n, v, place) -> references(source, v, place));
                } else if (!DATA.contains(name)) {
                  references(source, member, node);
                }
              });
      case JsonArray list -> {
        for (int i = 0; i < list.elements().size(); i++) {
          references(source, list.elements().get(i), at.element(i));
        }
      }
      default -> {}
    }
  }
}
