package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.core.SourcePosition;

/**
 * Collects the errors of all files and keeps the first ones in the order of files and places. For
 * one run and one thread.
 */
final class Errors {

  /** The most errors reported in one run. */
  static final int MAX = 100;

  /** How many errors are held before those beyond the first {@link #MAX} are dropped. */
  private static final int HELD = 5_000;

  private record Found(
      Rule rule,
      String file,
      Node node,
      @Nullable String pointer,
      @Nullable SourcePosition position,
      List<Part> parts) {}

  private static final Comparator<Found> ORDER =
      Comparator.comparing(Found::file).thenComparing(Found::node, Node::compare);

  private final List<Found> found = new ArrayList<>();
  private boolean more;

  /** An error at a place in a document. */
  void add(Rule rule, String file, Node node, Part... parts) {
    add(new Found(rule, file, node, null, null, List.of(parts)));
  }

  /** An error at a pointer that off-core has made. */
  void addAt(Rule rule, String file, String pointer) {
    add(new Found(rule, file, Node.ROOT, pointer, null, List.of()));
  }

  /** An error in a text that is no JSON. */
  void addAt(Rule rule, String file, SourcePosition position) {
    add(new Found(rule, file, Node.ROOT, null, position, List.of()));
  }

  private void add(Found error) {
    found.add(error);
    if (found.size() == HELD) {
      keepFirst();
    }
  }

  private void keepFirst() {
    found.sort(ORDER);
    if (found.size() > MAX) {
      more = true;
      found.subList(MAX, found.size()).clear();
    }
  }

  boolean isEmpty() {
    return found.isEmpty();
  }

  /** The errors with their texts, or the reason to have none. */
  InvalidDescription result() {
    keepFirst();
    List<DescriptionError> errors =
        found.stream()
            .map(e ->
                new DescriptionError(
                    e.rule(),
                    e.file(),
                    e.position() != null
                        ? null
                        : e.pointer() != null ? e.pointer() : e.node().pointer(),
                    e.position(),
                    e.parts()))
            .toList();
    return new InvalidDescription(errors, more);
  }
}
