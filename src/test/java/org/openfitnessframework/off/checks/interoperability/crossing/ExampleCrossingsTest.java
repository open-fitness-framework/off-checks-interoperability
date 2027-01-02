package org.openfitnessframework.off.checks.interoperability.crossing;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Given;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Run;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;

/** Auria and Borea with the published list, and variants of them (PROJ-12 AC-15 to AC-17). */
class ExampleCrossingsTest {

  private static final Pattern GAP =
      Pattern.compile(
          "TOO_FAR_APART 4 \\| (\\S+) \\S+ (\\S+) (\\S+) \\| (\\S+) \\S+ (\\S+) (\\S+) = (.*)");

  @TempDir Path dir;

  private Run run() throws Exception {
    return Crossings.run(dir, Given.published());
  }

  private static Matcher gapAtCrossing4(Run run) {
    assertThat(run.value()).isEqualTo("0.9");
    assertThat(run.details()).isEqualTo(Map.of("connectedCrossings", "9", "crossings", "10"));
    assertThat(run.gaps()).hasSize(1);
    Matcher gap = GAP.matcher(run.gaps().getFirst());
    assertThat(gap.matches()).as(run.gaps().getFirst()).isTrue();
    assertThat(Double.parseDouble(gap.group(7))).isBetween(14.97, 15.01);
    return gap;
  }

  private static void isConnected(Run run) {
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.gaps()).isEmpty();
  }

  @Test
  void onlyCrossing4OfVersion1IsNotConnected() throws Exception {
    TwoCountries.together(dir, "1");
    Run run = run();
    Matcher gap = gapAtCrossing4(run);
    System.out.println("PROJ-12 AC-15: " + gap.group(7) + " m at crossing 4");
    assertThat(List.of(gap.group(1), gap.group(2), gap.group(4), gap.group(5)))
        .containsExactly("auria", "tn-ro:RoadLink", "borea", "STR_ABS");

    // AC-17: 15 m are enough
    Given wider = Given.published().with(15, 50);
    isConnected(Crossings.run(dir, wider));
  }

  @Test
  void version2IsConnectedEverywhere() throws Exception {
    TwoCountries.together(dir, "2");
    isConnected(run());
  }

  /** AC-16. */
  @Test
  void theOtherOrderOfFoldersGivesTheSame() throws Exception {
    TwoCountries.together(dir.resolve("one"), "1");
    TwoCountries.copy("auria", "1", dir.resolve("two/b"));
    TwoCountries.copy("borea", "1", dir.resolve("two/a"));
    Matcher gap = gapAtCrossing4(Crossings.run(dir.resolve("one"), Given.published()));
    Matcher other = gapAtCrossing4(Crossings.run(dir.resolve("two"), Given.published()));
    assertThat(List.of(other.group(1), other.group(2), other.group(3), other.group(7)))
        .containsExactly("a", gap.group(5), gap.group(6), gap.group(7));
    assertThat(List.of(other.group(4), other.group(5), other.group(6)))
        .containsExactly("b", gap.group(2), gap.group(3));
  }

  /** AC-17: the nodes are only names. */
  @ParameterizedTest
  @ValueSource(strings = {"1", "2"})
  void theNodesOfBoreaAreNotNeeded(String version) throws Exception {
    TwoCountries.together(dir, version);
    Data.change(dir.resolve("borea/borea-roads.gpkg"), "DELETE FROM STR_KNO");
    if (version.equals("1")) {
      gapAtCrossing4(run());
    } else {
      isConnected(run());
    }
  }

  /** AC-17: the road of one side removed, whichever side it is. */
  @Test
  void aMissingRoadIsNamedBySide() throws Exception {
    TwoCountries.together(dir, "2");
    String link = TwoCountries.linkAt("borea", "2", 2);
    Data.change(
        dir.resolve("borea/borea-roads.gpkg"), "DELETE FROM STR_ABS WHERE ABS_NR = " + link);
    Run run = run();
    assertThat(run.value()).isEqualTo("0.9");
    assertThat(run.gaps()).containsExactly("ROAD_MISSING 2 | borea");
  }

  /** AC-17: a last link whose nodes no other link names. */
  @Test
  void aSeparateRoadIsNamedWithItsPart() throws Exception {
    TwoCountries.together(dir, "2");
    String link = TwoCountries.linkAt("borea", "2", 3);
    Data.change(
        dir.resolve("borea/borea-roads.gpkg"),
        "UPDATE STR_ABS SET KN_VON = 900001, KN_NACH = 900002 WHERE ABS_NR = " + link);
    Run run = run();
    assertThat(run.value()).isEqualTo("0.9");
    assertThat(run.gaps()).hasSize(1);
    assertThat(run.gaps().getFirst())
        .matches("NOT_ON_MAIN_NETWORK 3 \\| borea borea/borea-roads.gpkg STR_ABS \\d+ of 1");
    assertThat(run.hints()).contains("SEPARATE_PARTS borea = 1");
  }
}
