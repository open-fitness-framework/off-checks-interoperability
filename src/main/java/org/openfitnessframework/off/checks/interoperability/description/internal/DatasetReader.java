package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;

/** Reads one {@code dataset-description.json}. */
final class DatasetReader {

  /** The format this reader knows. */
  static final String FORMAT = "https://open-fitness-framework.org/formats/dataset-description/0.1";

  /** The most object types of a dataset. */
  static final int MAX_OBJECT_TYPES = 200;

  private static final Set<String> MEMBERS =
      Set.of("format", "title", "language", "objectTypes", "crs", "namespaces");
  private static final Set<String> OBJECT_TYPE_MEMBERS =
      Set.of("file", "source", "title", "description", "model", "properties", "additions");
  private static final Set<String> PROPERTY_MEMBERS =
      Set.of("from", "separator", Source.PREFIX, "linked", "codes");
  private static final Set<String> LINKED_MEMBERS = Set.of("file", "source", "via", "to");

  /** The most names in a list. */
  private static final int MAX_NAMES = 5;

  /** An element of the data: the name alone may occur in several object types. */
  private record DataElement(String file, String source, String name) {}

  private record Explained(DataElement element, Node node) {}

  private final Source source;
  private final String folder;
  private final Predicate<String> exists;
  private final Function<String, ModelReader.@Nullable Draft> models;
  private final Map<List<String>, Node> objectTypes = new HashMap<>();
  private final Map<DataElement, Node> located = new HashMap<>();
  private final List<Explained> explained = new ArrayList<>();

  /**
   * A reader for one description.
   *
   * @param source the file
   * @param folder its folder, {@code .} for the top folder
   * @param exists whether a path is a file of the snapshot
   * @param models reads a model file that exists; {@code null} if it cannot be read
   */
  DatasetReader(
      Source source,
      String folder,
      Predicate<String> exists,
      Function<String, ModelReader.@Nullable Draft> models) {
    this.source = source;
    this.folder = folder;
    this.exists = exists;
    this.models = models;
  }

  /** Reads the dataset; what has an error is left out. */
  @Nullable Dataset read(JsonValue json) {
    Node root = Node.ROOT;
    JsonObject description = source.object(json, root, Rule.OBJECT);
    if (description == null) {
      return null;
    }
    known(description, root, MEMBERS);
    String format = required(description, "format", root, Rule.TEXT);
    if (format != null && !format.equals(FORMAT)) {
      source.error(Rule.FORMAT, root.member(description, "format"));
    }
    present(description, "title", root);
    present(description, "language", root);
    String language = source.language(description, "language", root, Rule.TEXT, Rule.LANGUAGE);
    List<ObjectType> types = new ArrayList<>();
    if (present(description, "objectTypes", root)) {
      Node at = root.member(description, "objectTypes");
      JsonValue value = description.members().get("objectTypes");
      if (!(value instanceof JsonArray list) || list.elements().isEmpty()) {
        source.error(Rule.OBJECT_TYPES, at);
      } else if (list.elements().size() > MAX_OBJECT_TYPES) {
        source.error(Rule.LIMIT_OBJECT_TYPES, at);
      } else {
        for (int i = 0; i < list.elements().size(); i++) {
          objectType(list.elements().get(i), at.element(i), types);
        }
      }
    }
    for (Explained addition : explained) {
      Node other = located.get(addition.element());
      if (other != null) {
        source.error(Rule.SAME_ELEMENT, addition.node(), Part.pointer(other.pointer()));
      }
    }
    return new Dataset(
        folder,
        source.explanation(description, "title", root, Rule.TEXT),
        language == null ? "" : language,
        crs(description, root),
        namespaces(description, root),
        types);
  }

  private void known(JsonObject object, Node at, Set<String> members) {
    Source.each(
        object,
        at,
        (name, value, node) -> {
          if (!members.contains(name)) {
            source.error(Rule.UNKNOWN_MEMBER, node);
          }
        });
  }

  private boolean present(JsonObject object, String name, Node at) {
    if (object.members().containsKey(name)) {
      return true;
    }
    source.error(Rule.MISSING_MEMBER, at, Part.name(name));
    return false;
  }

  private @Nullable String required(JsonObject object, String name, Node at, Rule otherwise) {
    return present(object, name, at) ? source.text(object, name, at, otherwise) : null;
  }

  /** A required text that must not be empty. */
  private @Nullable String name(JsonObject object, String name, Node at) {
    String text = required(object, name, at, Rule.NAME);
    if (text != null && text.isEmpty()) {
      source.error(Rule.NAME, at.member(object, name));
      return null;
    }
    return text;
  }

  private Optional<String> crs(JsonObject description, Node root) {
    JsonValue value = description.members().get("crs");
    if (value == null) {
      return Optional.empty();
    }
    if (value instanceof JsonString crs && Addresses.isEpsg(crs.value())) {
      return Optional.of(crs.value());
    }
    source.error(Rule.CRS, root.member(description, "crs"));
    return Optional.empty();
  }

  private Map<String, String> namespaces(JsonObject description, Node root) {
    Map<String, String> result = new LinkedHashMap<>();
    JsonObject namespaces = member(description, "namespaces", root);
    if (namespaces != null) {
      Source.each(
          namespaces,
          root.member(description, "namespaces"),
          (prefix, value, node) -> {
            if (prefix.isEmpty()
                || prefix
                    .codePoints()
                    .anyMatch(c -> Character.isWhitespace(c) || c == ':' || c == '/')) {
              source.error(Rule.PREFIX, node);
            } else if (value instanceof JsonString address && !Source.isBlank(address.value())) {
              result.put(prefix, address.value());
            } else {
              source.error(Rule.NAME, node);
            }
          });
    }
    return result;
  }

  /** An optional member that is an object. */
  private @Nullable JsonObject member(JsonObject object, String name, Node at) {
    JsonValue value = object.members().get(name);
    return value == null ? null : source.object(value, at.member(object, name), Rule.OBJECT);
  }

  /** The path of a file in the snapshot, also if it does not exist there. */
  private @Nullable String file(JsonObject object, String name, Node at) {
    String path = source.text(object, name, at, Rule.TEXT);
    if (path == null) {
      return null;
    }
    Node node = at.member(object, name);
    if (path.indexOf('\\') >= 0
        || Arrays.stream(path.split("/", -1))
            .anyMatch(s -> s.isEmpty() || s.equals(".") || s.equals(".."))) {
      source.error(Rule.PATH, node, Part.name(path));
      return null;
    }
    String full = folder.equals(".") ? path : folder + "/" + path;
    if (!exists.test(full)) {
      source.error(Rule.NOT_FOUND, node, Part.name(path));
    }
    return full;
  }

  private void objectType(JsonValue json, Node at, List<ObjectType> types) {
    JsonObject entry = source.object(json, at, Rule.OBJECT);
    if (entry == null) {
      return;
    }
    known(entry, at, OBJECT_TYPE_MEMBERS);
    String file = present(entry, "file", at) ? file(entry, "file", at) : null;
    String name = name(entry, "source", at);
    if (file != null && name != null) {
      Node same = objectTypes.putIfAbsent(List.of(file, name), at);
      if (same != null) {
        source.error(Rule.SAME_OBJECT_TYPE, at, Part.pointer(same.pointer()));
      }
    }
    String modelFile = file(entry, "model", at);
    ModelReader.Draft draft =
        modelFile != null && exists.test(modelFile) ? models.apply(modelFile) : null;
    if (entry.members().containsKey("properties") && !entry.members().containsKey("model")) {
      source.error(Rule.NO_MODEL, at.member(entry, "properties"));
    }
    Map<List<String>, Location> locations = new LinkedHashMap<>();
    JsonObject properties = member(entry, "properties", at);
    if (properties != null) {
      Node node = at.member(entry, "properties");
      if (properties.members().size() > PropertyReader.MAX_PROPERTIES) {
        source.error(Rule.LIMIT_PROPERTIES, node);
      } else {
        Source.each(
            properties,
            node,
            (property, value, place) ->
                property(property, value, place, draft, file, name, locations));
      }
    }
    List<Element> additions = additions(entry, at, draft, file, name);
    Optional<String> title = source.explanation(entry, "title", at, Rule.TEXT);
    Optional<String> text = source.explanation(entry, "description", at, Rule.TEXT);
    Optional<Model> model = Optional.ofNullable(draft).map(ModelReader.Draft::model);
    if (file != null && name != null) {
      types.add(
          new ObjectType(
              file,
              name,
              model.flatMap(Model::title).or(() -> title),
              model.flatMap(Model::description).or(() -> text),
              Optional.ofNullable(modelFile),
              model,
              locations,
              additions));
    }
  }

  private List<Element> additions(
      JsonObject entry,
      Node at,
      ModelReader.@Nullable Draft draft,
      @Nullable String file,
      @Nullable String name) {
    JsonObject additions = member(entry, "additions", at);
    if (additions == null) {
      return List.of();
    }
    Node node = at.member(entry, "additions");
    Source.each(
        additions,
        node,
        (element, value, place) -> {
          PropertyReader.references(source, value, place);
          if (file != null && name != null) {
            explained.add(new Explained(new DataElement(file, name, element), place));
          }
        });
    return new PropertyReader(source, draft == null ? 0 : draft.count(), false)
        .all(additions, node, List.of(), Set.of());
  }

  private void property(
      String property,
      JsonValue json,
      Node at,
      ModelReader.@Nullable Draft draft,
      @Nullable String file,
      @Nullable String name,
      Map<List<String>, Location> locations) {
    if (draft != null && draft.lacks(property)) {
      source.error(Rule.UNKNOWN_PROPERTY, at);
    }
    JsonObject value = source.object(json, at, Rule.OBJECT);
    if (value == null) {
      return;
    }
    known(value, at, PROPERTY_MEMBERS);
    List<String> from = from(value, at);
    String separator = source.text(value, "separator", at, Rule.TEXT);
    if (from.size() > 1 && !value.members().containsKey("separator")) {
      source.error(Rule.NO_SEPARATOR, at);
    }
    boolean isLinked = value.members().containsKey("linked");
    Location.Linked linked = isLinked ? linked(value, at) : null;
    String holder = linked == null ? file : linked.file();
    String holderName = linked == null ? name : linked.source();
    if (holder != null && holderName != null && isLinked == (linked != null)) {
      for (String part : from) {
        located.putIfAbsent(new DataElement(holder, holderName, part), at.member(value, "from"));
      }
    }
    Element element = draft == null ? null : draft.find(property);
    boolean known = draft != null && element != null && !draft.isUnclear(element);
    Optional<String> prefix = Optional.empty();
    if (element == null || !known || element.kind() == Kind.IDENTIFIER) {
      prefix = source.prefix(value, at);
    } else if (value.members().containsKey(Source.PREFIX)) {
      source.error(Rule.PREFIX_WITHOUT_ID, at.member(value, Source.PREFIX));
    }
    Map<String, Optional<String>> codes = codes(value, at, known ? element : null);
    if (element != null) {
      locations.put(
          element.path(),
          new Location(
              from, Optional.ofNullable(separator), prefix, Optional.ofNullable(linked), codes));
    }
  }

  private List<String> from(JsonObject value, Node at) {
    JsonValue from = value.members().get("from");
    if (from == null) {
      return List.of();
    }
    if (from instanceof JsonString one) {
      // an empty name is a place that is not filled in yet
      return one.value().isEmpty() ? List.of() : List.of(one.value());
    }
    Node node = at.member(value, "from");
    if (!(from instanceof JsonArray list)
        || list.elements().size() < 2
        || list.elements().size() > MAX_NAMES) {
      source.error(Rule.FROM, node);
      return List.of();
    }
    return names(list, node);
  }

  /** The names in a list; one that is empty or no text is an error. */
  private List<String> names(JsonArray list, Node node) {
    List<String> names = new ArrayList<>();
    for (int i = 0; i < list.elements().size(); i++) {
      if (list.elements().get(i) instanceof JsonString part && !part.value().isEmpty()) {
        names.add(part.value());
      } else {
        source.error(Rule.NAME, node.element(i));
      }
    }
    return names;
  }

  private Location.@Nullable Linked linked(JsonObject value, Node at) {
    JsonObject linked = member(value, "linked", at);
    if (linked == null) {
      return null;
    }
    Node node = at.member(value, "linked");
    Set<String> members = LINKED_MEMBERS;
    if (linked.members().containsKey("linked")) {
      source.error(Rule.LINK_IN_LINK, node.member(linked, "linked"));
      members = new HashSet<>(LINKED_MEMBERS);
      members.add("linked");
    }
    known(linked, node, members);
    String file = present(linked, "file", node) ? file(linked, "file", node) : null;
    String name = name(linked, "source", node);
    List<String> via = via(linked, node);
    String to = linked.members().containsKey("to") ? name(linked, "to", node) : null;
    return file == null || name == null || via.isEmpty()
        ? null
        : new Location.Linked(file, name, via, Optional.ofNullable(to));
  }

  /** One name, or a list of one to five; empty after an error. */
  private List<String> via(JsonObject linked, Node at) {
    if (!(linked.members().get("via") instanceof JsonArray list)) {
      String one = name(linked, "via", at);
      return one == null ? List.of() : List.of(one);
    }
    Node node = at.member(linked, "via");
    if (list.elements().isEmpty() || list.elements().size() > MAX_NAMES) {
      source.error(Rule.VIA, node);
      return List.of();
    }
    return names(list, node);
  }

  /**
   * The codes of the data with the code of the model they stand for.
   *
   * @param element the property of the model, or {@code null} if its codes are not known because of
   *     another error
   */
  private Map<String, Optional<String>> codes(
      JsonObject value, Node at, @Nullable Element element) {
    Map<String, Optional<String>> result = new LinkedHashMap<>();
    JsonObject codes = member(value, "codes", at);
    if (codes == null) {
      return result;
    }
    Node node = at.member(value, "codes");
    if (codes.members().size() > PropertyReader.MAX_CODES) {
      source.error(Rule.LIMIT_CODES, node);
      return result;
    }
    Optional<CodeList> list = element == null ? Optional.empty() : element.codes();
    Set<String> listed =
        list.stream()
            .flatMap(l -> l.codes().stream())
            .map(CodeList.Code::value)
            .collect(Collectors.toSet());
    Optional<String> vocabulary = list.flatMap(CodeList::vocabulary);
    String type = element == null ? "" : element.type().orElse("");
    boolean isNumber = type.equals("integer") || type.equals("number");
    Source.each(
        codes,
        node,
        (code, target, place) -> {
          String text = null;
          if (target instanceof JsonString s) {
            text = isNumber ? Codes.numberInText(s.value()) : s.value();
          } else if (target instanceof JsonNumber n && (element == null || isNumber)) {
            text = Codes.number(n);
          }
          if (text == null) {
            source.error(Rule.CODE, place);
          } else if (Source.isBlank(text)) {
            result.put(code, Optional.empty());
          } else if (element != null) {
            Optional<String> meant = Codes.resolve(text, listed, vocabulary);
            if (meant.isEmpty()) {
              source.error(Rule.UNKNOWN_CODE, place);
            }
            result.put(code, meant);
          }
        });
    return result;
  }
}
