package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** One data file in a format of this package. */
interface DataFile extends AutoCloseable {

  /** Receives every object; what it has is in the elements of its type until the next one. */
  interface Objects {
    /**
     * One object.
     *
     * @param type its type
     * @param address where it is
     * @param key what links to it name, or {@code null} if nothing can
     */
    void object(TypeReading type, Part.Address address, @Nullable String key) throws StopReading;
  }

  /** An object type that the description does not mention. */
  record Undescribed(String name, OptionalLong objects) {}

  /**
   * The object type with a name of the description.
   *
   * @return the type, the same one for the same name, or {@code null} after an error
   */
  @Nullable TypeReading type(String source, DataErrors errors, DataErrors.Spot spot)
      throws StopReading, InterruptedException;

  /**
   * Reads the file.
   *
   * @param wanted the types whose objects are handed over; others are not counted either
   */
  void scan(Set<TypeReading> wanted, Objects objects) throws StopReading, InterruptedException;

  /** The sentence for a type without objects after a scan, or {@code null} if that is valid. */
  @Nullable DataRule missing(TypeReading type);

  /** The object types of the file that {@link #type} was not asked for, after a scan. */
  List<Undescribed> undescribed() throws StopReading, InterruptedException;

  @Override
  void close();
}
