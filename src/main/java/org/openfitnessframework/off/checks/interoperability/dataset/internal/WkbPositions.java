package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.function.Supplier;

/** Reads the positions of a geometry in well-known binary, always east before north. */
final class WkbPositions {

  /** The most geometries inside each other. */
  private static final int MAX_DEPTH = 100;

  // flags of an older form
  private static final int HAS_Z = 0x8000_0000;
  private static final int HAS_M = 0x4000_0000;
  private static final int HAS_SYSTEM = 0x2000_0000;

  private final ByteBuffer bytes;
  private final CommonSystem system;
  private final PositionCollector collector;
  private final Supplier<StopReading> damaged;

  private WkbPositions(
      ByteBuffer bytes,
      CommonSystem system,
      PositionCollector collector,
      Supplier<StopReading> damaged) {
    this.bytes = bytes;
    this.system = system;
    this.collector = collector;
    this.damaged = damaged;
  }

  /**
   * Reads a geometry from the current position of the bytes on.
   *
   * @throws StopReading if it ends too early or has a position that is no finite number
   */
  static void read(
      ByteBuffer bytes,
      CommonSystem system,
      PositionCollector collector,
      Supplier<StopReading> damaged)
      throws StopReading {
    try {
      if (!new WkbPositions(bytes, system, collector, damaged).geometry(1)) {
        collector.unread();
      }
    } catch (BufferUnderflowException e) {
      throw damaged.get();
    }
  }

  /** Reads a geometry; {@code false} if its type is not known, so that nothing more can be read. */
  private boolean geometry(int depth) throws StopReading {
    byte order = bytes.get();
    if (depth > MAX_DEPTH || order < 0 || order > 1) {
      throw damaged.get();
    }
    bytes.order(order == 1 ? ByteOrder.LITTLE_ENDIAN : ByteOrder.BIG_ENDIAN);
    int code = bytes.getInt();
    if ((code & HAS_SYSTEM) != 0) {
      bytes.getInt();
    }
    int plain = code & 0x0FFF_FFFF;
    int more = plain / 1000;
    if (more > 3) {
      return false;
    }
    int dimension =
        2
            + ((code & HAS_Z) != 0 || more == 1 || more == 3 ? 1 : 0)
            + ((code & HAS_M) != 0 || more == 2 || more == 3 ? 1 : 0);
    return switch (plain % 1000) {
      // a point
      case 1 -> {
        positions(1, dimension);
        yield true;
      }
      // a line, and arcs by points on them
      case 2, 8 -> {
        collector.open(true);
        positions(count(), dimension);
        collector.close(false);
        yield true;
      }
      // the rings of a polygon or triangle
      case 3, 17 -> {
        for (long ring = count(); ring > 0; ring--) {
          positions(count(), dimension);
        }
        yield true;
      }
      // several lines, or one of several parts
      case 5, 9, 11 -> {
        collector.open(false);
        boolean isKnown = parts(depth);
        collector.close(false);
        yield isKnown;
      }
      case 4, 6, 7, 10, 12, 15, 16 -> parts(depth);
      default -> false;
    };
  }

  private boolean parts(int depth) throws StopReading {
    for (long part = count(); part > 0; part--) {
      if (!geometry(depth + 1)) {
        return false;
      }
    }
    return true;
  }

  private long count() {
    return Integer.toUnsignedLong(bytes.getInt());
  }

  private void positions(long count, int dimension) throws StopReading {
    for (long i = 0; i < count; i++) {
      double east = bytes.getDouble();
      double north = bytes.getDouble();
      for (int more = 2; more < dimension; more++) {
        bytes.getDouble();
      }
      collector.position(system, east, north);
    }
  }
}
