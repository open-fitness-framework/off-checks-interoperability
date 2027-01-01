package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** An object type of a data file while it is read, also one that only holds linked values. */
abstract class TypeReading {

  private final String file;
  private final String source;
  private long objects;

  TypeReading(String file, String source) {
    this.file = file;
    this.source = source;
  }

  String file() {
    return file;
  }

  /** The name as the description writes it. */
  String source() {
    return source;
  }

  /** All forms of the name: as written, and alone. */
  abstract List<String> names();

  long objects() {
    return objects;
  }

  void countObject() {
    objects++;
  }

  /**
   * The element with a name or path of the description.
   *
   * @return the element, or {@code null} after an error
   */
  abstract @Nullable Slot find(String written, DataErrors errors, DataErrors.Spot spot);

  /** The element around a nested one that counts as described with it. */
  abstract @Nullable Slot containerOf(Slot slot);

  /** Whether an object of this type can point to objects of another one. */
  abstract boolean canLinkTo(TypeReading target);

  /** The elements of which the current object may have something. */
  abstract Collection<? extends Slot> current();

  /** All elements after reading. */
  abstract List<ElementView> elements();

  /** The names of described elements that no object has. */
  abstract List<String> neverFound();
}
