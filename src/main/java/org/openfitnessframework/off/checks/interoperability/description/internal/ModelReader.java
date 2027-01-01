package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;

/** Reads a model file in OGC Schemas 1.0. */
final class ModelReader {

  private static final JsonValue SCHEMA =
      new JsonString("https://json-schema.org/draft/2020-12/schema");

  private ModelReader() {}

  /**
   * A model with what a description needs to be checked against it. If the file has errors, the
   * model is as complete as possible.
   */
  static final class Draft {
    private final Model model;
    private final int count;
    private final boolean hasId;
    private final boolean complete;
    private final Set<List<String>> unclear;
    private final Map<String, Element> byName = new HashMap<>();

    private Draft(Model model, PropertyReader reader, boolean complete) {
      this.model = model;
      this.count = reader.count();
      this.hasId = reader.hasId();
      this.complete = complete && !reader.isFull();
      this.unclear = reader.unclear();
      // the exact name of a property comes before a path, a short path before a long one
      List<Element> level = model.elements();
      while (!level.isEmpty()) {
        List<Element> next = new ArrayList<>();
        for (Element element : level) {
          byName.putIfAbsent(String.join("/", element.path()), element);
          next.addAll(element.parts());
        }
        level = next;
      }
    }

    Model model() {
      return model;
    }

    /** How many properties the model has, nested ones included. */
    int count() {
      return count;
    }

    boolean hasId() {
      return hasId;
    }

    /** The element with a name, or a path of names with {@code /}. */
    @Nullable Element find(String name) {
      return byName.get(name);
    }

    /** Whether the model is good enough to say that it does not have a name. */
    boolean lacks(String name) {
      if (!complete || byName.containsKey(name)) {
        return false;
      }
      for (int i = name.indexOf('/'); i >= 0; i = name.indexOf('/', i + 1)) {
        Element container = byName.get(name.substring(0, i));
        if (container != null && unclear.contains(container.path())) {
          return false;
        }
      }
      return true;
    }

    /** Whether an element has an error in the model file. */
    boolean isUnclear(Element element) {
      return unclear.contains(element.path());
    }
  }

  /** Reads a model; {@code null} if it is no object. */
  static @Nullable Draft read(Source source, JsonValue json) {
    Node root = Node.ROOT;
    JsonObject schema = source.object(json, root, Rule.MODEL_OBJECT);
    if (schema == null) {
      return null;
    }
    PropertyReader.references(source, schema, root);
    if (!SCHEMA.equals(schema.members().get("$schema"))) {
      source.error(Rule.MODEL_SCHEMA, place(schema, "$schema"));
    }
    String id = schema.members().get("$id") instanceof JsonString s ? s.value() : "";
    if (!Addresses.isHttp(id)) {
      source.error(Rule.MODEL_ID, place(schema, "$id"));
    }
    if (!new JsonString("object").equals(schema.members().get("type"))) {
      source.error(Rule.MODEL_TYPE, place(schema, "type"));
    }
    PropertyReader reader = new PropertyReader(source, 0, false);
    JsonValue properties = schema.members().get("properties");
    List<Element> elements = List.of();
    // what a reference at the top would bring is not known
    boolean complete = !schema.members().containsKey("$ref");
    Set<String> required = new HashSet<>(reader.required(schema, root));
    if (properties != null) {
      Node at = root.member(schema, "properties");
      JsonObject all = source.object(properties, at, Rule.MODEL_OBJECT);
      if (all == null) {
        complete = false;
      } else {
        elements = reader.all(all, at, List.of(), required);
      }
    }
    Model model =
        new Model(
            id,
            source.explanation(schema, "title", root, Rule.MODEL_TEXT),
            source.explanation(schema, "description", root, Rule.MODEL_TEXT),
            Optional.ofNullable(
                source.language(
                    schema, "x-off-language", root, Rule.MODEL_TEXT, Rule.MODEL_LANGUAGE)),
            elements);
    return new Draft(model, reader, complete);
  }

  private static Node place(JsonObject schema, String name) {
    return schema.members().containsKey(name) ? Node.ROOT.member(schema, name) : Node.ROOT;
  }
}
