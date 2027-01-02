package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** The conversion to ETRS89 and distances, compared with PROJ (PROJ-11 AC-3 to AC-5, AC-8). */
class CommonSystemTest {

  private static final double MILLIMETRE = 0.001;

  /**
   * The numbers of every line of a file with reference values; its head says how they were made.
   */
  private static List<double[]> reference(String name) {
    try (Stream<String> lines = Files.lines(Path.of("src/test/resources/fixtures", name))) {
      return lines
          .filter(l -> !l.startsWith("#"))
          .map(l -> Stream.of(l.split(",")).mapToDouble(Double::parseDouble).toArray())
          .toList();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static @Nullable Position find(int epsg, double east, double north) {
    return Objects.requireNonNull(CommonSystem.of(epsg)).position(east, north);
  }

  private static Position position(double epsg, double east, double north) {
    Position position = find((int) epsg, east, north);
    assertThat(position).as("%s %s %s", epsg, east, north).isNotNull();
    return Objects.requireNonNull(position);
  }

  @Test
  void positionsDifferFromProjByAtMostOneMillimetre() {
    List<double[]> positions = reference("etrs89-positions.csv");
    assertThat(positions).hasSizeGreaterThanOrEqualTo(30);
    double most = 0;
    for (double[] p : positions) {
      double difference = position(p[0], p[3], p[4]).distance(new Position(p[1], p[2]));
      assertThat(difference).as("%s %s %s", p[0], p[1], p[2]).isLessThanOrEqualTo(MILLIMETRE);
      most = Math.max(most, difference);
    }
    System.out.println("PROJ-11 AC-4: at most " + most + " m from PROJ");
  }

  @Test
  void distancesDifferFromProjByAtMostOneMillimetre() {
    List<double[]> pairs = reference("etrs89-distances.csv");
    assertThat(pairs).hasSizeGreaterThanOrEqualTo(30).anyMatch(p -> p[0] != p[3]);
    double most = 0;
    for (double[] p : pairs) {
      Position first = position(p[0], p[1], p[2]);
      Position second = position(p[3], p[4], p[5]);
      assertThat(first.distance(second)).isCloseTo(p[6], within(MILLIMETRE));
      assertThat(second.distance(first)).isEqualTo(first.distance(second));
      most = Math.max(most, Math.abs(first.distance(second) - p[6]));
    }
    System.out.println("PROJ-11 AC-5: at most " + most + " m from PROJ");
  }

  /** The same last digit on every computer: pinned, not only compared within a tolerance. */
  @Test
  void theLastDigitIsFixed() {
    Position position = position(25832, 426857.987717, 5427937.523342);
    assertThat(position).isEqualTo(new Position(49.00000000005759, 7.9999999999944285));
    assertThat(position.distance(new Position(49, 8.01))).isEqualTo(731.7179330047544);
  }

  @Test
  void theAreaHasItsBounds() {
    assertThat(find(4258, -16.1, 33.26)).isEqualTo(new Position(33.26, -16.1));
    assertThat(find(4258, 38.01, 84.73)).isEqualTo(new Position(84.73, 38.01));
    assertThat(find(4258, -16.1000001, 50)).isNull();
    assertThat(find(4258, 38.0100001, 50)).isNull();
    assertThat(find(4258, 10, 33.2599999)).isNull();
    assertThat(find(4258, 10, 84.7300001)).isNull();
  }

  @Test
  void aZoneReachesNineDegreesFromItsMeridian() {
    // calculated by PROJ 9.5.1 as in etrs89-positions.csv: latitude 50, longitude 17.999 and 18.001
    assertThat(find(25832, 1144464.120271, 5577547.284876)).isNotNull();
    assertThat(find(25832, 1144607.137705, 5577564.637607)).isNull();
  }

  @Test
  void farAwayNumbersNeverLookRight() {
    double aroundTheEarth = 2 * 2 * 9_997_964.943;
    for (double[] far :
        List.of(
            new double[] {500_000, 5_500_000 + aroundTheEarth},
            new double[] {500_000, 5_500_000 - aroundTheEarth},
            new double[] {500_000, 2 * 9_997_964.943 - 5_500_000},
            new double[] {5_500_000, 500_000},
            new double[] {1e300, 5_500_000},
            new double[] {500_000, -1e300},
            new double[] {0, 0})) {
      assertThat(find(25832, far[0], far[1])).as("%s %s", far[0], far[1]).isNull();
    }
  }

  @Test
  void onlyTheSevenSystemsAreSupported() {
    for (int epsg : List.of(4258, 3043, 3044, 3045)) {
      assertThat(Objects.requireNonNull(CommonSystem.of(epsg)).isNorthFirst()).isTrue();
    }
    for (int epsg : List.of(25831, 25832, 25833)) {
      assertThat(Objects.requireNonNull(CommonSystem.of(epsg)).isNorthFirst()).isFalse();
    }
    for (int epsg : List.of(4326, 4937, 25834, 3046, 5514, Slot.UNKNOWN_SYSTEM)) {
      assertThat(CommonSystem.of(epsg)).isNull();
    }
  }
}
