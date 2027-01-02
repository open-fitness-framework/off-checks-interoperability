package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Supplier;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLStreamReader;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** A file in GML 3.2, read as a stream. */
final class GmlFile implements DataFile {

  /** The most object types that the description does not mention. */
  static final int MAX_UNDESCRIBED = 1_000;

  /** The most geometries of an object whose positions are read. */
  static final int MAX_GEOMETRIES = 100_000;

  private static final String WFS = "http://www.opengis.net/wfs";
  private static final Set<String> MEMBERS = Set.of("member", "featureMember", "featureMembers");
  private static final Set<String> COORDINATES =
      Set.of("pos", "posList", "coordinates", "coord", "pointRep");

  private static final Map<String, GeometryType> GEOMETRIES =
      Map.ofEntries(
          Map.entry("Point", GeometryType.POINT),
          Map.entry("LineString", GeometryType.LINE),
          Map.entry("Curve", GeometryType.LINE),
          Map.entry("OrientableCurve", GeometryType.LINE),
          Map.entry("CompositeCurve", GeometryType.LINE),
          Map.entry("LinearRing", GeometryType.LINE),
          Map.entry("Ring", GeometryType.LINE),
          Map.entry("Polygon", GeometryType.POLYGON),
          Map.entry("Surface", GeometryType.POLYGON),
          Map.entry("OrientableSurface", GeometryType.POLYGON),
          Map.entry("CompositeSurface", GeometryType.POLYGON),
          Map.entry("MultiPoint", GeometryType.MULTI_POINT),
          Map.entry("MultiCurve", GeometryType.MULTI_LINE),
          Map.entry("MultiLineString", GeometryType.MULTI_LINE),
          Map.entry("MultiSurface", GeometryType.MULTI_POLYGON),
          Map.entry("MultiPolygon", GeometryType.MULTI_POLYGON),
          Map.entry("PolyhedralSurface", GeometryType.OTHER),
          Map.entry("TriangulatedSurface", GeometryType.OTHER),
          Map.entry("Tin", GeometryType.OTHER),
          Map.entry("MultiGeometry", GeometryType.OTHER),
          Map.entry("GeometricComplex", GeometryType.OTHER),
          Map.entry("Grid", GeometryType.OTHER),
          Map.entry("RectifiedGrid", GeometryType.OTHER),
          Map.entry("Solid", GeometryType.OTHER),
          Map.entry("CompositeSolid", GeometryType.OTHER),
          Map.entry("MultiSolid", GeometryType.OTHER));

  private final Path path;
  private final String name;
  private final Map<String, String> namespaces;
  private final Positions positions;
  private final Map<QName, GmlType> byName = new HashMap<>();
  private Scan last;

  GmlFile(Path path, String name, Map<String, String> namespaces, Positions positions) {
    this.path = path;
    this.name = name;
    this.namespaces = namespaces;
    this.positions = positions;
    this.last = new Scan(Set.of(), (type, address, key) -> {});
  }

  @Override
  public @Nullable TypeReading type(String source, DataErrors errors, DataErrors.Spot spot) {
    QName written = GmlType.split(source);
    if (written == null) {
      errors.add(DataRule.OBJECT, spot, Part.name(source));
      return null;
    }
    String namespace = namespaces.get(written.getPrefix());
    if (namespace == null) {
      errors.add(DataRule.PREFIX, spot, Part.name(written.getPrefix()));
      return null;
    }
    // two prefixes may mean the same namespace, so that two entries share the type
    QName qname = new QName(namespace, written.getLocalPart());
    return byName.computeIfAbsent(qname, q -> new GmlType(name, source, namespaces));
  }

  @Override
  public void scan(Set<TypeReading> wanted, Objects objects)
      throws StopReading, InterruptedException {
    last = new Scan(wanted, objects);
    XmlStream.read(path, last);
    if (!last.isGml) {
      throw new StopReading(DataRule.FORMAT, 0, 0);
    }
  }

  @Override
  public @Nullable DataRule missing(TypeReading type) {
    return type.objects() == 0 && last.hasObjects ? DataRule.OBJECT : null;
  }

  @Override
  public List<Undescribed> undescribed() {
    return last.others.values().stream()
        .map(o -> new Undescribed(o.name, OptionalLong.of(o.objects)))
        .toList();
  }

  @Override
  public void close() {
    // the file is only open during a scan
  }

  /** An object type that the description does not mention. */
  private static final class Other {
    private final String name;
    private long objects;

    Other(String name) {
      this.name = name;
    }
  }

  /** What is inside one occurrence of an element that is counted. */
  private static final class Content {
    private final GmlNode node;
    private @Nullable StringBuilder text;
    private boolean value;
    private boolean reason;
    private @Nullable String reference;

    Content(GmlNode node) {
      this.node = node;
      this.text = node.readsText() ? new StringBuilder() : null;
    }
  }

  /** An open element. */
  private static final class Frame {
    private final @Nullable GmlNode node;
    private final @Nullable Content content;
    private final int system;
    private final boolean holdsCoordinates;

    Frame(@Nullable GmlNode node, @Nullable Content content, int system, boolean holdsCoordinates) {
      this.node = node;
      this.content = content;
      this.system = system;
      this.holdsCoordinates = holdsCoordinates;
    }
  }

  /** The outermost geometry in a property. */
  private static final class Geometry {
    private final GeometryType type;
    private final int depth;
    private final int system;
    private final Set<Integer> systems = new TreeSet<>();
    private final @Nullable PositionCollector collector;
    private final @Nullable GmlPositions positions;
    private boolean hasContent;

    Geometry(
        GeometryType type,
        int depth,
        int system,
        Positions positions,
        Supplier<StopReading> damaged) {
      this.type = type;
      this.depth = depth;
      this.system = system;
      this.collector =
          positions == Positions.IGNORED
              ? null
              : new PositionCollector(type, positions == Positions.CONVERTED, damaged);
      this.positions = collector == null ? null : new GmlPositions(collector, damaged);
    }
  }

  /** One pass over the file. */
  private final class Scan implements XmlStream.Events {
    private final Set<TypeReading> wanted;
    private final Objects objects;
    private final Map<QName, Other> others = new LinkedHashMap<>();
    private final List<Frame> frames = new ArrayList<>();
    private final List<Content> contents = new ArrayList<>();
    private boolean isGml;
    private boolean hasObjects;
    private boolean inMember;

    // the current object
    private int objectDepth;
    private @Nullable GmlType type;
    private @Nullable String id;
    private int line;
    private int column;
    private int keptText;
    private @Nullable Geometry geometry;
    private int geometries;

    Scan(Set<TypeReading> wanted, Objects objects) {
      this.wanted = wanted;
      this.objects = objects;
    }

    @Override
    public void start(XMLStreamReader reader, int atLine, int atColumn) throws StopReading {
      int depth = frames.size() + 1;
      QName qname = new QName(text(reader.getNamespaceURI()), reader.getLocalName());
      isGml = isGml || usesGml(reader, qname);
      if (depth == 2 && MEMBERS.contains(qname.getLocalPart())) {
        // the root is a collection, whatever it looked like so far
        endObject(false);
        inMember = true;
      }
      if (depth == 1) {
        boolean isCollection =
            qname.getLocalPart().equals("FeatureCollection")
                && (qname.getNamespaceURI().equals(Xml.GML_32)
                    || qname.getNamespaceURI().startsWith(WFS));
        if (!isCollection && byName.containsKey(qname)) {
          beginObject(reader, qname, depth, atLine, atColumn);
        }
      } else if (depth == 3 && inMember) {
        beginObject(reader, qname, depth, atLine, atColumn);
      }
      frames.add(type == null ? outside(reader) : inside(reader, qname, depth, type));
    }

    private boolean usesGml(XMLStreamReader reader, QName qname) {
      if (qname.getNamespaceURI().equals(Xml.GML_32)) {
        return true;
      }
      for (int i = 0; i < reader.getNamespaceCount(); i++) {
        if (Xml.GML_32.equals(reader.getNamespaceURI(i))) {
          return true;
        }
      }
      return false;
    }

    private static String text(@Nullable String text) {
      return text == null ? "" : text;
    }

    private void beginObject(
        XMLStreamReader reader, QName qname, int depth, int atLine, int atColumn)
        throws StopReading {
      hasObjects = hasObjects || depth > 1;
      objectDepth = depth;
      line = atLine;
      column = atColumn;
      GmlType known = byName.get(qname);
      if (known != null) {
        type = wanted.contains(known) ? known : null;
        return;
      }
      Other other = others.get(qname);
      if (other == null) {
        if (others.size() == MAX_UNDESCRIBED) {
          throw new StopReading(DataRule.LIMIT_TYPES, 0, 0);
        }
        String prefix = text(reader.getPrefix());
        other =
            new Other(
                prefix.isEmpty() ? qname.getLocalPart() : prefix + ":" + qname.getLocalPart());
        others.put(qname, other);
      }
      other.objects++;
    }

    private int systemAround() {
      return frames.isEmpty() ? Slot.UNKNOWN_SYSTEM : frames.getLast().system;
    }

    /** An element that belongs to no object; only its reference system matters. */
    private Frame outside(XMLStreamReader reader) {
      int system = systemAround();
      for (int i = 0; i < reader.getAttributeCount(); i++) {
        if (isSystem(reader, i)) {
          system = Epsg.code(Xml.trim(reader.getAttributeValue(i)));
        }
      }
      return new Frame(null, null, system, false);
    }

    private static boolean isSystem(XMLStreamReader reader, int i) {
      return reader.getAttributeLocalName(i).equals("srsName")
          && text(reader.getAttributeNamespace(i)).isEmpty();
    }

    private Frame inside(XMLStreamReader reader, QName qname, int depth, GmlType current)
        throws StopReading {
      GmlNode node = depth == objectDepth ? current.root() : null;
      GmlNode parent = frames.isEmpty() ? null : frames.getLast().node;
      boolean isBounds =
          depth == objectDepth + 1
              && qname.getNamespaceURI().equals(Xml.GML_32)
              && qname.getLocalPart().equals("boundedBy");
      if (node == null && parent != null) {
        // the bounds of an object only matter if the description names them
        node = isBounds ? parent.child(qname) : current.child(parent, qname);
        if (node != null) {
          node.markFound(text(reader.getPrefix()), qname.getLocalPart());
        }
      }
      Content content = null;
      if (node != null && geometry != null) {
        node.markInsideGeometry();
      }
      if (node != null && (node.isElement() || (geometry == null && node.isWatched()))) {
        content = new Content(node);
        contents.add(content);
        current.touch(node);
      }
      int system = systemAround();
      for (int i = 0; i < reader.getAttributeCount(); i++) {
        String namespace = text(reader.getAttributeNamespace(i));
        String local = reader.getAttributeLocalName(i);
        String value = Xml.trim(reader.getAttributeValue(i));
        GmlNode attribute =
            node == null || node.attributes().isEmpty()
                ? null
                : node.attributes().get(new QName(namespace, local));
        if (isSystem(reader, i)) {
          system = Epsg.code(value);
        } else if (value.isEmpty()) {
          if (attribute != null && attribute.keepsLinks()) {
            current.touch(attribute);
            attribute.addLink("");
          }
          continue;
        } else if (namespace.equals(Xml.XLINK) && local.equals("href")) {
          refer(value, attribute != null);
        } else if (namespace.isEmpty()
            && local.equals("nilReason")
            && content != null
            && content.node.isElement()) {
          content.reason = true;
          current.reason(content.node);
        } else if (depth == objectDepth && namespace.equals(Xml.GML_32) && local.equals("id")) {
          id = value;
        }
        if (attribute != null) {
          attribute.markFound(text(reader.getAttributePrefix(i)), local);
          current.touch(attribute);
          attribute.markValue();
          keep(attribute, value, value, current);
        }
      }
      GeometryType shape =
          qname.getNamespaceURI().equals(Xml.GML_32) ? GEOMETRIES.get(qname.getLocalPart()) : null;
      if (geometry == null && shape != null && depth > objectDepth + 1 && node != null) {
        geometry = geometry(shape, depth, system, contents.getFirst().node, current);
      }
      if (geometry != null && geometry.positions != null) {
        geometry.positions.start(reader, qname.getNamespaceURI().equals(Xml.GML_32), system);
      }
      boolean holdsCoordinates =
          qname.getNamespaceURI().equals(Xml.GML_32) && COORDINATES.contains(qname.getLocalPart());
      return new Frame(node, content, system, holdsCoordinates);
    }

    private Geometry geometry(
        GeometryType shape, int depth, int system, GmlNode property, GmlType current)
        throws StopReading {
      if (positions != Positions.IGNORED && ++geometries > MAX_GEOMETRIES) {
        throw new StopReading(DataRule.LIMIT_GEOMETRIES, line, column);
      }
      Supplier<StopReading> damaged =
          () ->
              new StopReading(
                  DataRule.POSITION, line, column, current.source(), property.path(), null);
      return new Geometry(shape, depth, system, positions, damaged);
    }

    /**
     * An address counts for the element that has it and for all around it. One that the description
     * names is no value that it leaves out.
     */
    private void refer(String address, boolean isNamed) {
      for (Content content : contents) {
        content.value |= !isNamed || content.node.isElement();
        if (content.reference == null) {
          content.reference = address;
        }
      }
    }

    /** Keeps the text of a value as far as it is needed. */
    private void keep(GmlNode node, String text, String link, GmlType current) throws StopReading {
      node.compare(text);
      if (node.keepsText()) {
        addLength(text.length(), current);
        node.addText(text);
      }
      if (node.keepsKeys()) {
        addLength(text.length(), current);
        node.addKey(text);
      }
      if (node.keepsLinks()) {
        node.addLink(References.name(link, name));
      }
      if (node.keepsTargets()) {
        node.addTarget(References.target(link, name));
      }
    }

    private void addLength(int length, GmlType current) throws StopReading {
      keptText += length;
      if (keptText > Limit.VALUE_LENGTH.value()) {
        throw new StopReading(DataRule.LIMIT_OBJECT_TEXT, current.source(), null);
      }
    }

    @Override
    public void text(XMLStreamReader reader) throws StopReading {
      if (type == null || contents.isEmpty()) {
        return;
      }
      char[] chars = reader.getTextCharacters();
      int start = reader.getTextStart();
      int length = reader.getTextLength();
      boolean isBlank = Xml.isAllWhitespace(chars, start, length);
      for (Content content : contents) {
        content.value |= !isBlank;
        if (content.text != null && (!isBlank || !content.text.isEmpty())) {
          if (content.text.length() + length > 2 * Limit.VALUE_LENGTH.value()) {
            if (!content.node.needsWholeText()) {
              content.node.stopCounting();
              content.text = null;
              continue;
            }
            throw new StopReading(DataRule.LIMIT_OBJECT_TEXT, type.source(), null);
          }
          content.text.append(chars, start, length);
        }
      }
      if (geometry != null && geometry.positions != null) {
        geometry.positions.text(chars, start, length);
      }
      if (geometry != null && !isBlank) {
        geometry.hasContent = true;
        Frame frame = frames.getLast();
        if (frame.holdsCoordinates) {
          geometry.systems.add(frame.system);
        }
      }
    }

    @Override
    public void end() throws StopReading {
      int depth = frames.size();
      Frame frame = frames.removeLast();
      if (depth == 2) {
        inMember = false;
      }
      if (type == null) {
        return;
      }
      if (geometry != null && geometry.positions != null) {
        geometry.positions.end();
      }
      if (geometry != null && geometry.depth == depth) {
        endGeometry(geometry, contents.getFirst().node);
        geometry = null;
      }
      if (frame.content != null) {
        contents.removeLast();
        endContent(frame.content, type);
      }
      if (depth == objectDepth) {
        endObject(true);
      }
    }

    private static void endGeometry(Geometry geometry, GmlNode property) {
      property.expectGeometry();
      if (geometry.hasContent) {
        Set<Integer> systems =
            geometry.systems.isEmpty() ? Set.of(geometry.system) : geometry.systems;
        property.addGeometry(geometry.type, systems);
        if (geometry.collector != null) {
          property.addLocated(geometry.collector.result(systems));
        }
      }
    }

    private void endContent(Content content, GmlType current) throws StopReading {
      if (!content.value) {
        if (content.node.keepsLinks() && !content.reason) {
          content.node.addLink("");
        }
        return;
      }
      content.node.markValue();
      if (content.text != null) {
        String text = Xml.trim(content.text.toString());
        String reference = content.reference;
        if (text.isEmpty() && reference != null) {
          text = reference;
        }
        keep(content.node, text, reference == null ? text : reference, current);
      }
    }

    /** Hands over the object, or forgets it if it was none. */
    private void endObject(boolean isObject) throws StopReading {
      GmlType current = type;
      if (current != null) {
        if (isObject) {
          Part.Address address = Part.id(id == null ? line + ":" + column : id);
          hasObjects = true;
          objects.object(current, address, id);
        }
        current.clear();
      }
      type = null;
      id = null;
      objectDepth = 0;
      keptText = 0;
      geometry = null;
      geometries = 0;
      contents.clear();
    }
  }
}
