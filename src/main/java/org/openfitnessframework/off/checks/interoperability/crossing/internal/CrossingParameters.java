package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * What a check of crossings is given.
 *
 * @param crossings the list of crossings
 * @param links the model whose objects are the links of a network
 * @param searchRadiusMetres how far from a crossing its ends may be
 * @param toleranceMetres how far apart two ends may be that are connected; 0 if the check has none
 * @param codeList the address of the code list of the property to compare, if the check has one
 */
public record CrossingParameters(
    ArtifactRef crossings,
    ArtifactRef links,
    int searchRadiusMetres,
    int toleranceMetres,
    Optional<String> codeList) {

  /** The limitation of a result when the parameters contradict each other. */
  public static final String PARAMETERS_INVALID = "PARAMETERS_INVALID";

  private static final String CROSSINGS = "crossings";
  private static final String LINKS = "links";
  private static final String TOLERANCE = "toleranceMetres";
  private static final String RADIUS = "searchRadiusMetres";
  private static final String CODE_LIST = "codeList";
  private static final int MAX_TOLERANCE = 100;
  private static final int MAX_RADIUS = 1_000;

  /**
   * Reads the parameters of a check with a tolerance.
   *
   * @param parameters the parameters of the statement
   * @return the parameters; empty if they do not have the form that the definition demands, or if
   *     the search radius is smaller than the tolerance, which its schema cannot refuse
   */
  public static Optional<CrossingParameters> withTolerance(JsonObject parameters) {
    Map<String, JsonValue> members = parameters.members();
    int tolerance = number(members.get(TOLERANCE), MAX_TOLERANCE);
    return tolerance > 0 && members.keySet().equals(Set.of(CROSSINGS, LINKS, TOLERANCE, RADIUS))
        ? read(members, tolerance, Optional.empty())
            .filter(read -> read.searchRadiusMetres() >= tolerance)
        : Optional.empty();
  }

  /**
   * Reads the parameters of a check that compares a property with a code list.
   *
   * @param parameters the parameters of the statement
   * @return the parameters; empty if they do not have the form that the definition demands
   */
  public static Optional<CrossingParameters> withCodeList(JsonObject parameters) {
    Map<String, JsonValue> members = parameters.members();
    return members.get(CODE_LIST) instanceof JsonString codeList
            && !codeList.value().isEmpty()
            && members.keySet().equals(Set.of(CROSSINGS, LINKS, RADIUS, CODE_LIST))
        ? read(members, 0, Optional.of(codeList.value()))
        : Optional.empty();
  }

  private static Optional<CrossingParameters> read(
      Map<String, JsonValue> members, int tolerance, Optional<String> codeList) {
    ArtifactRef crossings = reference(members.get(CROSSINGS));
    ArtifactRef links = reference(members.get(LINKS));
    int radius = number(members.get(RADIUS), MAX_RADIUS);
    return radius == 0 || crossings == null || links == null
        ? Optional.empty()
        : Optional.of(new CrossingParameters(crossings, links, radius, tolerance, codeList));
  }

  private static @Nullable ArtifactRef reference(@Nullable JsonValue value) {
    if (value == null) {
      return null;
    }
    var reference = ArtifactRef.read(value);
    return reference.isValid() ? reference.value() : null;
  }

  /** A whole number from 1 to a largest one, otherwise 0; 5.0 is one too, as in JSON Schema. */
  private static int number(@Nullable JsonValue value, int max) {
    if (!(value instanceof JsonNumber n)) {
      return 0;
    }
    double number = Double.parseDouble(n.text());
    return number >= 1 && number <= max && number == (int) number ? (int) number : 0;
  }
}
