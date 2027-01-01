package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/** The types of geometries, the same for all formats. */
public enum GeometryType {
  /** A point. */
  POINT,
  /** A line or a curve. */
  LINE,
  /** A polygon or another surface. */
  POLYGON,
  /** Several points. */
  MULTI_POINT,
  /** Several lines or curves. */
  MULTI_LINE,
  /** Several polygons or surfaces. */
  MULTI_POLYGON,
  /** Anything else, for example a collection of different geometries or a solid. */
  OTHER;

  /** The type of a code in well-known binary, also with height or measure. */
  static GeometryType ofWkb(int code) {
    // the highest bits are flags of an older form, the thousands say which coordinates there are
    return switch ((code & 0x0FFF_FFFF) % 1000) {
      case 1 -> POINT;
      case 2, 8, 9, 13 -> LINE;
      case 3, 10, 14, 17 -> POLYGON;
      case 4 -> MULTI_POINT;
      case 5, 11 -> MULTI_LINE;
      case 6, 12 -> MULTI_POLYGON;
      default -> OTHER;
    };
  }
}
