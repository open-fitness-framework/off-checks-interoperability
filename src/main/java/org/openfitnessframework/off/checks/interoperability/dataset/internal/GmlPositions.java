package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;
import java.util.function.Supplier;
import javax.xml.stream.XMLStreamReader;
import org.jspecify.annotations.Nullable;

/** Reads the positions of one geometry in GML, element by element, without keeping their text. */
final class GmlPositions {

  /** Lines and segments that start at their first position and end at their last. */
  private static final Set<String> SEQUENCES =
      Set.of(
          "LineString",
          "LinearRing",
          "LineStringSegment",
          "GeodesicString",
          "Geodesic",
          "Arc",
          "ArcString",
          "ArcByBulge",
          "ArcStringByBulge",
          "CubicSpline",
          "Bezier");

  /** Lines that are made of parts. */
  private static final Set<String> COMPOSED =
      Set.of("Curve", "CompositeCurve", "OrientableCurve", "Ring", "MultiCurve", "MultiLineString");

  /** Segments whose positions do not say where they end. */
  private static final Set<String> WITHOUT_ENDS =
      Set.of(
          "Circle",
          "ArcByCenterPoint",
          "CircleByCenterPoint",
          "BSpline",
          "OffsetCurve",
          "Clothoid");

  /** What may refer to a part of a line that is somewhere else. */
  private static final Set<String> REFERENCES =
      Set.of("curveMember", "baseCurve", "pointProperty", "lineStringMember");

  private static final Set<String> NOT_READ = Set.of("coordinates", "coord", "pointRep");

  /** The longest number. */
  private static final int MAX_NUMBER = 1_000;

  private enum Kind {
    OTHER,
    SEQUENCE,
    COMPOSED,
    BACKWARDS,
    POS,
    POS_LIST,
    NOT_READ
  }

  /** An open element; the dimension is 0 if none is stated, and negative if it is no number. */
  private record Open(Kind kind, int dimension, @Nullable CommonSystem system) {}

  private final PositionCollector collector;
  private final Supplier<StopReading> damaged;
  private final Deque<Open> elements = new ArrayDeque<>();

  // the coordinates of the current element
  private final StringBuilder number = new StringBuilder();
  private long numbers;
  private double first;

  GmlPositions(PositionCollector collector, Supplier<StopReading> damaged) {
    this.collector = collector;
    this.damaged = damaged;
  }

  /**
   * An element of the geometry starts, first the geometry itself.
   *
   * @param isGml whether it belongs to GML
   * @param system the reference system that holds here
   */
  void start(XMLStreamReader reader, boolean isGml, int system) {
    String name = isGml ? reader.getLocalName() : "";
    Open around = elements.peek();
    String stated = attribute(reader, "", "srsDimension");
    int dimension =
        stated == null ? around == null ? 0 : around.dimension() : dimension(Xml.trim(stated));
    Kind kind = kind(name, reader);
    if (kind == Kind.SEQUENCE || kind == Kind.COMPOSED || kind == Kind.BACKWARDS) {
      collector.open(kind == Kind.SEQUENCE);
    }
    if (WITHOUT_ENDS.contains(name)
        || (REFERENCES.contains(name) && attribute(reader, Xml.XLINK, "href") != null)) {
      collector.breakLine();
    }
    elements.push(new Open(kind, dimension, CommonSystem.of(system)));
    numbers = 0;
  }

  private static @Nullable String attribute(XMLStreamReader reader, String namespace, String name) {
    for (int i = 0; i < reader.getAttributeCount(); i++) {
      String of = reader.getAttributeNamespace(i);
      if (reader.getAttributeLocalName(i).equals(name)
          && (of == null ? "" : of).equals(namespace)) {
        return reader.getAttributeValue(i);
      }
    }
    return null;
  }

  private static Kind kind(String name, XMLStreamReader reader) {
    if (name.equals("pos")) {
      return Kind.POS;
    }
    if (name.equals("posList")) {
      return Kind.POS_LIST;
    }
    if (NOT_READ.contains(name)) {
      return Kind.NOT_READ;
    }
    if (SEQUENCES.contains(name)) {
      return Kind.SEQUENCE;
    }
    if (!COMPOSED.contains(name)) {
      return Kind.OTHER;
    }
    String orientation = attribute(reader, "", "orientation");
    return name.equals("OrientableCurve")
            && orientation != null
            && Xml.trim(orientation).equals("-")
        ? Kind.BACKWARDS
        : Kind.COMPOSED;
  }

  private static int dimension(String stated) {
    return stated.length() == 1 && stated.charAt(0) >= '2' && stated.charAt(0) <= '9'
        ? stated.charAt(0) - '0'
        : -1;
  }

  /** A text of the current element, or a part of one. */
  void text(char[] chars, int start, int length) throws StopReading {
    Open element = elements.element();
    if (element.system() == null) {
      return;
    }
    if (element.kind() == Kind.NOT_READ) {
      collector.unread();
    } else if (element.kind() == Kind.POS || element.kind() == Kind.POS_LIST) {
      for (int i = start; i < start + length; i++) {
        char c = chars[i];
        if (c == ' ' || c == '\n' || c == '\r' || c == '\t') {
          endNumber(element, element.system());
        } else if (number.length() == MAX_NUMBER) {
          throw damaged.get();
        } else {
          number.append(c);
        }
      }
    }
  }

  /** The current element ends. */
  void end() throws StopReading {
    Open element = elements.pop();
    switch (element.kind()) {
      case SEQUENCE, COMPOSED -> collector.close(false);
      case BACKWARDS -> collector.close(true);
      case POS, POS_LIST -> {
        if (element.system() != null) {
          endNumber(element, element.system());
          endPositions(element);
        }
      }
      case OTHER, NOT_READ -> {}
    }
  }

  private void endPositions(Open element) throws StopReading {
    boolean isComplete =
        element.kind() == Kind.POS
            ? numbers != 1
            : numbers == 0 || numbers % dimensionOfList(element) == 0;
    if (!isComplete) {
      throw damaged.get();
    }
  }

  private int dimensionOfList(Open element) throws StopReading {
    if (element.dimension() < 0) {
      throw damaged.get();
    }
    return element.dimension() == 0 ? 2 : element.dimension();
  }

  /** Every position has the two axes of the plane first; what follows them is ignored. */
  private void endNumber(Open element, CommonSystem system) throws StopReading {
    if (number.isEmpty()) {
      return;
    }
    long axis = element.kind() == Kind.POS ? numbers : numbers % dimensionOfList(element);
    numbers++;
    if (axis == 0) {
      first = number();
    } else if (axis == 1) {
      double second = number();
      collector.position(
          system, system.isNorthFirst() ? second : first, system.isNorthFirst() ? first : second);
    }
    number.setLength(0);
  }

  private double number() throws StopReading {
    for (int i = 0; i < number.length(); i++) {
      // Java also reads other forms, such as 1d or 0x1p3
      if ("0123456789+-.eE".indexOf(number.charAt(i)) < 0) {
        throw damaged.get();
      }
    }
    try {
      return Double.parseDouble(number.toString());
    } catch (NumberFormatException e) {
      throw damaged.get();
    }
  }
}
