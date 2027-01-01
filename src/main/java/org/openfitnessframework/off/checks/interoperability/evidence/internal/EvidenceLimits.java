package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.model.ExecutionStatus;
import org.openfitnessframework.off.core.model.RecordKind;
import org.openfitnessframework.off.core.model.ResultReason;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.CheckResult;

/**
 * How much the evidence lists, from the check configuration. The limits change only what is listed,
 * never the counts or the result.
 *
 * @param maxGroups the most groups listed, for gaps and hints each
 * @param maxOccurrencesPerGroup the most occurrences listed per group
 */
public record EvidenceLimits(int maxGroups, int maxOccurrencesPerGroup) {

  /** The limitation of a result when the check configuration is not valid. */
  public static final String CHECK_CONFIGURATION_INVALID = "CHECK_CONFIGURATION_INVALID";

  /** The default of both limits. */
  public static final int DEFAULT = 100;

  /** The largest value of both limits; the smallest is 1. */
  public static final int MAX = 10_000;

  private static final String MAX_GROUPS = "maxGroups";
  private static final String MAX_OCCURRENCES_PER_GROUP = "maxOccurrencesPerGroup";

  /** Checks the range. */
  public EvidenceLimits {
    if (!inRange(maxGroups) || !inRange(maxOccurrencesPerGroup)) {
      throw new IllegalArgumentException("a limit is a whole number from 1 to " + MAX);
    }
  }

  /**
   * Reads the limits of a check configuration.
   *
   * @param configuration the configuration, or {@code null} for the defaults
   * @return the limits, or empty if a value is not a whole number from 1 to 10,000 or a member is
   *     unknown; the check then returns {@link #invalidConfiguration(CheckContext)}
   */
  public static Optional<EvidenceLimits> read(@Nullable JsonObject configuration) {
    Map<String, JsonValue> members = configuration == null ? Map.of() : configuration.members();
    if (!Set.of(MAX_GROUPS, MAX_OCCURRENCES_PER_GROUP).containsAll(members.keySet())) {
      return Optional.empty();
    }
    int groups = limit(members.get(MAX_GROUPS));
    int occurrences = limit(members.get(MAX_OCCURRENCES_PER_GROUP));
    return inRange(groups) && inRange(occurrences)
        ? Optional.of(new EvidenceLimits(groups, occurrences))
        : Optional.empty();
  }

  /**
   * The result of a check whose configuration is not valid: no value, and {@link
   * #CHECK_CONFIGURATION_INVALID} as its limitation.
   *
   * @param context the input of the check
   * @return {@code earl:cantTell} for a test, {@code error} for a measurement
   */
  public static CheckResult invalidConfiguration(CheckContext context) {
    List<String> limitation = List.of(CHECK_CONFIGURATION_INVALID);
    return context.definition().kind() == RecordKind.TEST
        ? CheckResult.cantTell(ResultReason.EXECUTION_ERROR).withLimitations(limitation)
        : CheckResult.measurement(ExecutionStatus.ERROR).withLimitations(limitation);
  }

  /** The value of a member, the default without one, 0 if it is no whole number in range. */
  private static int limit(@Nullable JsonValue value) {
    if (value == null) {
      return DEFAULT;
    }
    if (value instanceof JsonNumber n && n.isSafeInteger()) {
      long number = Long.parseLong(n.text());
      return number >= 1 && number <= MAX ? (int) number : 0;
    }
    return 0;
  }

  private static boolean inRange(int limit) {
    return limit >= 1 && limit <= MAX;
  }
}
