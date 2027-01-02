package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.Set;
import java.util.function.BiPredicate;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.description.internal.Dataset;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Kind;
import org.openfitnessframework.off.checks.interoperability.description.internal.Location;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;
import org.openfitnessframework.off.core.json.JsonPointer;

/**
 * Reads one dataset: ties its description to the data, collects linked values, counts. For one run
 * and one thread. A file that fails is left out from then on, so that the errors of all others are
 * still found.
 */
final class Reading implements AutoCloseable {

  /** The most described objects of a dataset. */
  static final int MAX_OBJECTS = 100_000;

  /** Room for the places inside one property of the description. */
  private static final int SPOTS = 12;

  // after the up to five places in from
  private static final int SPOT_SOURCE = 5;
  private static final int SPOT_VIA = 6;
  private static final int SPOT_TO = 11;

  /** An object type of the description with its values. */
  private record Described(
      ObjectType description, @Nullable TypeReading reading, List<Value> values) {}

  /** A place in the description that names an object type of a file. */
  private record Named(String file, TypeReading type, DataErrors.Spot spot) {}

  private final Path snapshot;
  private final Dataset dataset;
  private final DataErrors errors;
  private final BiPredicate<ObjectType, Element> wanted;
  private final Positions positions;
  private final Optional<LineRequest> lines;
  private final String descriptionFile;
  private final Map<String, Optional<DataFile>> files = new LinkedHashMap<>();
  private final List<Described> described = new ArrayList<>();
  private final List<Named> named = new ArrayList<>();
  private final List<Links> links = new ArrayList<>();
  private int order;
  private boolean tooMany;

  /**
   * A reading.
   *
   * @param wanted for which properties the addresses of objects without a value are needed
   * @param positions what is done with the positions of geometries
   * @param lines the lines that are read: the names that their references point to, and their codes
   */
  Reading(
      Path snapshot,
      Dataset dataset,
      DataErrors errors,
      BiPredicate<ObjectType, Element> wanted,
      Positions positions,
      Optional<LineRequest> lines) {
    this.snapshot = snapshot;
    this.dataset = dataset;
    this.errors = errors;
    this.wanted = wanted;
    this.positions = positions;
    this.lines = lines;
    this.descriptionFile = dataset.file();
  }

  private String in(String name) {
    return dataset.path().equals(".") ? name : dataset.path() + "/" + name;
  }

  /** What is done with one file. */
  private interface Step<T> {
    @Nullable T run(DataFile file) throws StopReading, InterruptedException;
  }

  /** Works with a file; after an error the file is closed and left out. */
  private <T> @Nullable T with(String name, Step<T> step) throws InterruptedException {
    Optional<DataFile> file = files.get(name);
    if (file == null) {
      file = open(name);
      files.put(name, file);
    }
    if (file.isEmpty()) {
      return null;
    }
    try {
      return step.run(file.get());
    } catch (StopReading e) {
      tooMany |= e.rule() == DataRule.TOO_MANY;
      errors.add(name, e);
      file.get().close();
      files.put(name, Optional.empty());
      return null;
    }
  }

  private Optional<DataFile> open(String name) throws InterruptedException {
    try {
      return Optional.of(
          Formats.open(snapshot.resolve(name), name, dataset.namespaces(), positions));
    } catch (StopReading e) {
      errors.add(name, e);
      return Optional.empty();
    }
  }

  private DataErrors.Spot spot(int number, String... tokens) {
    StringBuilder pointer = new StringBuilder();
    for (String token : tokens) {
      pointer.append('/').append(JsonPointer.escape(token));
    }
    return new DataErrors.Spot(descriptionFile, number, pointer.toString());
  }

  /** Ties every name and path of the description to the data. */
  void bind() throws InterruptedException {
    for (int i = 0; i < dataset.objectTypes().size(); i++) {
      ObjectType type = dataset.objectTypes().get(i);
      String number = Integer.toString(i);
      TypeReading reading =
          type(type.file(), type.source(), spot(order++, "objectTypes", number, "source"));
      List<Value> values = new ArrayList<>();
      described.add(new Described(type, reading, values));
      Map<List<String>, Element> elements = new HashMap<>();
      type.model().ifPresent(m -> index(m.elements(), elements));
      for (Map.Entry<List<String>, Location> e : type.locations().entrySet()) {
        Element element = Objects.requireNonNull(elements.get(e.getKey()));
        Value value = located(number, reading, element, e.getValue());
        if (value != null) {
          if (wanted.test(type, element)) {
            value.keepGaps();
          }
          values.add(value);
        }
      }
      for (Element addition : type.additions()) {
        DataErrors.Spot at = spot(order++, "objectTypes", number, "additions", addition.name());
        Slot slot = reading == null ? null : reading.find(addition.name(), errors, at);
        if (reading != null && slot != null) {
          Value value =
              new Value(addition, true, List.of(slot), "", addition.prefix(), Map.of(), null);
          explain(reading, slot, value);
          slot.countValuesOf(value);
          values.add(value);
        }
      }
    }
  }

  private static void index(List<Element> elements, Map<List<String>, Element> all) {
    for (Element element : elements) {
      all.put(element.path(), element);
      index(element.parts(), all);
    }
  }

  private @Nullable TypeReading type(String file, String source, DataErrors.Spot spot)
      throws InterruptedException {
    TypeReading type = with(file, f -> f.type(source, errors, spot));
    if (type != null) {
      named.add(new Named(file, type, spot));
    }
    return type;
  }

  private static void explain(TypeReading type, Slot slot, Value value) {
    slot.explain(value);
    Slot container = type.containerOf(slot);
    if (container != null) {
      container.explain(value);
    }
  }

  /** A property of the model with its place; {@code null} if it has none or after an error. */
  private @Nullable Value located(
      String number, @Nullable TypeReading owner, Element element, Location location)
      throws InterruptedException {
    boolean isReference = lines.filter(l -> l.references().contains(element.path())).isPresent();
    boolean isCode = lines.filter(l -> l.isCode(element.path())).isPresent();
    String[] at = {"objectTypes", number, "properties", String.join("/", element.path())};
    int first = order;
    order += SPOTS;
    TypeReading holder = owner;
    LinkedValues linked = null;
    List<Slot> link = List.of();
    Slot to = null;
    if (location.linked().isPresent()) {
      Location.Linked place = location.linked().get();
      holder =
          type(
              place.file(),
              place.source(),
              spot(first + SPOT_SOURCE, with(at, "linked", "source")));
      if (holder != null) {
        link = via(holder, place, first, at);
      }
      if (owner != null && place.to().isPresent()) {
        DataErrors.Spot spot = spot(first + SPOT_TO, with(at, "linked", "to"));
        to = owner.find(place.to().get(), errors, spot);
      }
      if (holder != null && !link.isEmpty() && (to != null || place.to().isEmpty())) {
        // without an owner there is an error, and nothing is counted
        linked =
            new LinkedValues(
                owner == null ? holder : owner,
                links(holder, link),
                to,
                isReference || isCode || element.kind() == Kind.CODE);
      }
    }
    if (holder == null) {
      return null;
    }
    List<Slot> parts = new ArrayList<>();
    for (int i = 0; i < location.from().size(); i++) {
      String[] from =
          location.from().size() == 1 ? with(at, "from") : with(at, "from", Integer.toString(i));
      Slot slot = holder.find(location.from().get(i), errors, spot(first + i, from));
      if (slot != null) {
        parts.add(slot);
      }
    }
    if (parts.isEmpty()
        || parts.size() < location.from().size()
        || (location.linked().isPresent() && linked == null)) {
      return null;
    }
    Value value =
        new Value(
            element,
            false,
            parts,
            location.separator().orElse(""),
            location.prefix(),
            location.codes(),
            linked);
    if (isReference) {
      value.readTargets();
    }
    if (isCode) {
      value.readCodes();
    }
    if (linked != null) {
      linked.links().add(value);
      for (Slot slot : link) {
        explain(holder, slot, value);
      }
      if (owner != null && to != null) {
        explain(owner, to, value);
      }
    }
    for (Slot part : parts) {
      explain(holder, part, value);
      part.countValuesOf(value);
    }
    return value;
  }

  /** The elements that point to other objects, each once; empty after an error. */
  private List<Slot> via(TypeReading holder, Location.Linked place, int first, String[] at) {
    List<Slot> slots = new ArrayList<>();
    boolean isComplete = true;
    for (int i = 0; i < place.via().size(); i++) {
      String[] via =
          place.via().size() == 1
              ? with(at, "linked", "via")
              : with(at, "linked", "via", Integer.toString(i));
      Slot slot = holder.find(place.via().get(i), errors, spot(first + SPOT_VIA + i, via));
      if (slot == null) {
        isComplete = false;
      } else if (!slots.contains(slot)) {
        slots.add(slot);
      }
    }
    return isComplete ? slots : List.of();
  }

  private static String[] with(String[] tokens, String... more) {
    String[] all = Arrays.copyOf(tokens, tokens.length + more.length);
    System.arraycopy(more, 0, all, tokens.length, more.length);
    return all;
  }

  private Links links(TypeReading holder, List<Slot> via) {
    for (Links known : links) {
      if (known.isThrough(holder, via)) {
        return known;
      }
    }
    Links added = new Links(holder, via);
    links.add(added);
    return added;
  }

  /** Reads the objects of some types, file by file, until there are too many. */
  private void scan(
      Collection<String> names, Collection<TypeReading> types, DataFile.Objects objects)
      throws InterruptedException {
    Map<String, Set<TypeReading>> byFile = new LinkedHashMap<>();
    names.forEach(name -> byFile.put(name, new LinkedHashSet<>()));
    for (TypeReading type : types) {
      byFile.computeIfAbsent(type.file(), f -> new LinkedHashSet<>()).add(type);
    }
    for (Map.Entry<String, Set<TypeReading>> e : byFile.entrySet()) {
      if (tooMany) {
        return;
      }
      with(
          e.getKey(),
          file -> {
            file.scan(e.getValue(), objects);
            return file;
          });
    }
  }

  /** Stops at the first object too many, whatever its file and type. */
  private static final class Limited implements DataFile.Objects {
    private final DataFile.Objects objects;
    private int count;

    Limited(DataFile.Objects objects) {
      this.objects = objects;
    }

    @Override
    public void object(TypeReading type, Part.Address address, @Nullable String key)
        throws StopReading {
      if (++count > MAX_OBJECTS) {
        throw new StopReading(DataRule.TOO_MANY, 0, 0);
      }
      objects.object(type, address, key);
    }
  }

  /** Collects what linked objects hold. */
  void link() throws InterruptedException {
    Map<TypeReading, List<Links>> byHolder = new LinkedHashMap<>();
    for (Links link : links) {
      byHolder.computeIfAbsent(link.holder(), h -> new ArrayList<>()).add(link);
    }
    scan(
        List.of(),
        byHolder.keySet(),
        new Limited((type, address, key) -> {
          for (Links link : byHolder.getOrDefault(type, List.of())) {
            link.read(address);
          }
        }));
  }

  /** Counts objects and values. */
  void count() throws InterruptedException {
    Map<TypeReading, List<Value>> values = new LinkedHashMap<>();
    for (Described d : described) {
      if (d.reading() != null) {
        // two entries share a type if their prefixes mean the same namespace
        values.computeIfAbsent(d.reading(), r -> new ArrayList<>()).addAll(d.values());
      }
    }
    for (Named name : named) {
      values.putIfAbsent(name.type(), List.of());
    }
    // also files without a known object type, so that their errors are found
    scan(
        List.copyOf(files.keySet()),
        values.keySet(),
        new Limited((type, address, key) -> {
          type.countObject();
          for (Slot slot : type.current()) {
            slot.count();
          }
          for (Value value : values.getOrDefault(type, List.of())) {
            value.count(type, address, key);
          }
        }));
    if (tooMany) {
      return;
    }
    for (Named name : named) {
      DataRule rule = with(name.file(), f -> f.missing(name.type()));
      if (rule != null) {
        errors.add(rule, name.spot(), Part.name(name.type().source()));
      }
    }
  }

  /** The view after counting without errors. */
  DatasetView view(List<String> snapshotFiles) throws InterruptedException {
    List<Hint> hints = new ArrayList<>();
    Optional<String> none = Optional.empty();
    OptionalLong unknown = OptionalLong.empty();
    for (String file : notDescribed(snapshotFiles)) {
      hints.add(new Hint(Hint.Code.FILE_NOT_DESCRIBED, file, none, none, unknown));
    }
    for (String file : List.copyOf(files.keySet())) {
      List<DataFile.Undescribed> types = with(file, DataFile::undescribed);
      for (DataFile.Undescribed type : types == null ? List.<DataFile.Undescribed>of() : types) {
        hints.add(
            new Hint(
                Hint.Code.OBJECT_TYPE_NOT_DESCRIBED,
                file,
                Optional.of(type.name()),
                none,
                type.objects()));
      }
    }
    Set<TypeReading> seen = new HashSet<>();
    for (Named name : named) {
      if (seen.add(name.type())) {
        for (String path : name.type().neverFound()) {
          hints.add(
              new Hint(
                  Hint.Code.PATH_NEVER_FOUND,
                  name.file(),
                  Optional.of(name.type().source()),
                  Optional.of(path),
                  unknown));
        }
      }
    }
    List<ObjectTypeView> types = new ArrayList<>();
    for (Described d : described) {
      TypeReading reading = Objects.requireNonNull(d.reading());
      for (Value value : d.values()) {
        if (value.ambiguous() > 0) {
          hints.add(
              new Hint(
                  Hint.Code.LINK_AMBIGUOUS,
                  reading.file(),
                  Optional.of(reading.source()),
                  Optional.of(value.name()),
                  OptionalLong.of(value.ambiguous())));
        }
      }
      types.add(
          new ObjectTypeView(
              d.description(),
              reading.names(),
              reading.objects(),
              reading.elements(),
              d.values().stream().map(v -> v.view(reading.objects())).toList()));
    }
    return new DatasetView(dataset, types, hints, snapshot);
  }

  private List<String> notDescribed(List<String> snapshotFiles) {
    Set<String> known = new HashSet<>(files.keySet());
    known.add(descriptionFile);
    dataset.objectTypes().forEach(t -> t.modelFile().ifPresent(known::add));
    String folder = in("");
    return snapshotFiles.stream()
        .filter(f -> f.startsWith(folder) && !known.contains(f))
        .sorted()
        .toList();
  }

  /** What is done with an element of an object that has geometries. */
  private interface AtPlace {
    void geometries(Slot slot, Place place);
  }

  /** Hands over every geometry of the described object types. */
  void geometries(GeometryVisitor visitor) throws InterruptedException {
    eachWithGeometries((slot, place) ->
        slot.systems()
            .forEach((codes, geometries) -> {
              List<OptionalInt> systems =
                  codes.stream().sorted().map(code -> Epsg.known(code)).toList();
              for (int i = 0; i < geometries; i++) {
                visitor.geometry(place, systems);
              }
            }));
  }

  /** The same geometries with their positions. */
  void positions(PositionVisitor visitor) throws InterruptedException {
    eachWithGeometries(
        (slot, place) -> slot.located().forEach(geometry -> visitor.geometry(place, geometry)));
  }

  private void eachWithGeometries(AtPlace visitor) throws InterruptedException {
    Set<TypeReading> types = new LinkedHashSet<>();
    for (Described d : described) {
      if (d.reading() != null) {
        types.add(d.reading());
      }
    }
    scan(
        List.of(),
        types,
        (type, address, key) -> {
          for (Slot slot : type.current()) {
            if (slot.systems().isEmpty()) {
              continue;
            }
            Place place =
                Place.file(type.file()).type(type.source()).property(slot.path()).object(address);
            visitor.geometries(slot, place);
          }
        });
  }

  /** The values of an object type that are needed for lines. */
  private record Line(
      int type, @Nullable Slot geometry, List<Value> references, @Nullable Value code) {
    /** Whether something of it may be on linked objects. */
    boolean isLinked() {
      return references.stream().anyMatch(value -> value.linked() != null)
          || (code != null && code.linked() != null);
    }
  }

  /** Hands over every object that the model of a request describes. */
  void lines(LineRequest request, LineVisitor visitor) throws InterruptedException {
    Map<TypeReading, Line> byType = new LinkedHashMap<>();
    for (int i = 0; i < described.size(); i++) {
      Described d = described.get(i);
      if (d.reading() == null
          || d.description().model().filter(m -> m.id().equals(request.model())).isEmpty()) {
        continue;
      }
      // additions follow the properties of the model; one may have the name of a property
      Slot geometry = null;
      Value code = null;
      List<Value> references = new ArrayList<>();
      for (Value value : d.values()) {
        if (value.isAddition()) {
          continue;
        }
        if (value.element().path().equals(request.geometry())) {
          geometry = value.slot();
        } else if (request.references().contains(value.element().path())) {
          references.add(value);
        } else if (request.isCode(value.element().path())) {
          code = value;
        }
      }
      byType.putIfAbsent(d.reading(), new Line(i, geometry, references, code));
    }
    if (byType.values().stream().anyMatch(Line::isLinked)) {
      link();
    }
    scan(
        List.of(),
        byType.keySet(),
        (type, address, key) -> {
          Line line = Objects.requireNonNull(byType.get(type));
          List<String> names = new ArrayList<>();
          for (Value value : line.references()) {
            names.addAll(outcome(value, key).texts());
          }
          visitor.line(
              line.type(),
              address,
              line.geometry() == null ? List.of() : List.copyOf(line.geometry().located()),
              names,
              line.code() == null ? List.of() : line.code().codes(outcome(line.code(), key)));
        });
  }

  /** What the current object has, on itself or on linked objects. */
  private static Value.Outcome outcome(Value value, @Nullable String key) {
    LinkedValues linked = value.linked();
    return linked == null ? value.read() : linked.outcome(linked.match(key));
  }

  /** An identifier of an object type, by the position of the type in the description. */
  private record Identifier(int type, Value value) {}

  /** Hands over one identifier of every object, for all object types that have so many. */
  void identifiers(int number, IdentifierVisitor visitor) throws InterruptedException {
    Map<TypeReading, List<Identifier>> direct = new LinkedHashMap<>();
    Map<Identifier, TypeReading> linked = new LinkedHashMap<>();
    for (int i = 0; i < described.size(); i++) {
      TypeReading type = described.get(i).reading();
      List<Value> identifiers =
          described.get(i).values().stream()
              .filter(v -> v.element().kind() == Kind.IDENTIFIER)
              .toList();
      if (type == null || number >= identifiers.size()) {
        continue;
      }
      Identifier identifier = new Identifier(i, identifiers.get(number));
      if (identifier.value().linked() == null) {
        direct.computeIfAbsent(type, t -> new ArrayList<>()).add(identifier);
      } else {
        linked.put(identifier, type);
      }
    }
    scan(
        List.of(),
        direct.keySet(),
        (type, address, key) -> {
          for (Identifier identifier : direct.getOrDefault(type, List.of())) {
            Value.Outcome outcome = identifier.value().read();
            visitor.identifier(
                identifier.type(),
                address,
                outcome.presence(),
                identifier.value().identifiers(outcome));
          }
        });
    if (!linked.isEmpty()) {
      link();
      for (Map.Entry<Identifier, TypeReading> e : linked.entrySet()) {
        linked(e.getKey(), e.getValue(), visitor);
      }
    }
  }

  /**
   * An object without a value is known from the links; the values come with the linked objects,
   * which are read again, so that no list of them is kept.
   */
  private void linked(Identifier identifier, TypeReading type, IdentifierVisitor visitor)
      throws InterruptedException {
    Value value = identifier.value();
    LinkedValues linked = Objects.requireNonNull(value.linked());
    Map<Integer, List<Part.Address>> waiting = new HashMap<>();
    scan(
        List.of(),
        List.of(type),
        (t, address, key) -> {
          LinkedValues.Match match = linked.match(key);
          Value.Outcome outcome = linked.outcome(match);
          if (outcome.presence() == Presence.WITH_VALUE) {
            waiting.computeIfAbsent(match.number(), n -> new ArrayList<>(1)).add(address);
          } else {
            visitor.identifier(identifier.type(), address, outcome.presence(), List.of());
          }
        });
    scan(
        List.of(),
        List.of(linked.links().holder()),
        (t, address, key) -> {
          Value.Outcome outcome = value.read();
          if (outcome.presence() == Presence.WITH_VALUE) {
            for (String target : linked.links().keys()) {
              List<Part.Address> targets = waiting.remove(linked.links().find(target));
              if (targets != null) {
                for (Part.Address a : targets) {
                  visitor.identifier(
                      identifier.type(), a, outcome.presence(), value.identifiers(outcome));
                }
              }
            }
          }
        });
  }

  @Override
  public void close() {
    files.values().forEach(f -> f.ifPresent(DataFile::close));
  }
}
