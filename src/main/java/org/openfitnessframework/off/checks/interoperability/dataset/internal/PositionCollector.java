package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Receives the positions of one geometry in the order of the data, whatever the format, and keeps
 * only what the view shows: whether all lie in the area, and the ends of a line.
 */
final class PositionCollector {

  /** How far apart two parts may be that follow each other, in metres. */
  private static final double GAP = 0.001;

  /** A part of a line while it is read. */
  private static final class Path {
    /** Its own positions follow each other; otherwise only its parts do. */
    private final boolean sequence;

    private @Nullable Position first;
    private @Nullable Position last;
    private boolean broken;

    Path(boolean sequence) {
      this.sequence = sequence;
    }

    void add(@Nullable Position from, @Nullable Position to) {
      if (first == null) {
        first = from;
      }
      last = to;
    }
  }

  private final GeometryType type;
  private final boolean converts;
  private final Supplier<StopReading> damaged;
  private final Deque<Path> paths = new ArrayDeque<>();
  private boolean hasPosition;
  private boolean unread;
  private boolean outside;
  private boolean insideIfSwapped = true;

  /**
   * A collector for one geometry.
   *
   * @param converts whether the result is needed; otherwise positions are only checked
   * @param damaged the error for a position that is none
   */
  PositionCollector(GeometryType type, boolean converts, Supplier<StopReading> damaged) {
    this.type = type;
    this.converts = converts;
    this.damaged = damaged;
    paths.push(new Path(false));
  }

  /**
   * A line or a part of one starts.
   *
   * @param sequence whether its own positions follow each other; otherwise it is made of parts
   */
  void open(boolean sequence) {
    paths.push(new Path(sequence));
  }

  /** The last line or part that was opened ends, and follows what came before it. */
  void close(boolean backwards) {
    Path part = paths.pop();
    Path whole = paths.element();
    whole.broken |= part.broken;
    Position from = backwards ? part.last : part.first;
    Position to = backwards ? part.first : part.last;
    if (from == null || to == null) {
      return;
    }
    Position before = whole.last;
    whole.broken |= before != null && before.distance(from) > GAP;
    whole.add(from, to);
  }

  /** The current line has a part whose ends are not known. */
  void breakLine() {
    paths.element().broken = true;
  }

  /** The geometry has positions in a form that is not read. */
  void unread() {
    unread = true;
  }

  /** One position, by its axes and not by their order. */
  void position(CommonSystem system, double east, double north) throws StopReading {
    if (!Double.isFinite(east) || !Double.isFinite(north)) {
      throw damaged.get();
    }
    hasPosition = true;
    if (!converts) {
      return;
    }
    Position position = system.position(east, north);
    outside |= position == null;
    insideIfSwapped = insideIfSwapped && system.position(north, east) != null;
    Path path = paths.element();
    if (path.sequence && position != null) {
      path.add(position, position);
    } else {
      path.broken = true;
    }
  }

  /** What the view shows, with the systems of all parts as in {@link Slot#addGeometry}. */
  LocatedGeometry result(Set<Integer> systems) {
    OptionalInt unsupported =
        systems.stream()
            .mapToInt(s -> s)
            .filter(s -> s != Slot.UNKNOWN_SYSTEM && CommonSystem.of(s) == null)
            .min();
    LocatedGeometry.Fit fit = fit(unsupported.isPresent(), systems);
    Path whole = paths.element();
    Position first = whole.first;
    Position last = whole.last;
    boolean hasEnds = fit == LocatedGeometry.Fit.IN_AREA && !whole.broken;
    LocatedGeometry located = new LocatedGeometry(type, fit, unsupported, Optional.empty());
    return hasEnds && located.isLine() && first != null && last != null
        ? new LocatedGeometry(type, fit, unsupported, Optional.of(new Ends(first, last)))
        : located;
  }

  private LocatedGeometry.Fit fit(boolean isUnsupported, Set<Integer> systems) {
    if (isUnsupported) {
      return LocatedGeometry.Fit.SYSTEM_NOT_SUPPORTED;
    }
    if (systems.contains(Slot.UNKNOWN_SYSTEM)) {
      return LocatedGeometry.Fit.SYSTEM_UNKNOWN;
    }
    if (outside) {
      return insideIfSwapped && !unread
          ? LocatedGeometry.Fit.AXES_SWAPPED
          : LocatedGeometry.Fit.OUTSIDE_AREA;
    }
    return unread || !hasPosition ? LocatedGeometry.Fit.NOT_READABLE : LocatedGeometry.Fit.IN_AREA;
  }
}
