package org.openfitnessframework.off.checks.interoperability.crossing;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Given;
import org.openfitnessframework.off.checks.interoperability.crossing.Crossings.Run;
import org.openfitnessframework.off.checks.interoperability.example.TwoCountries;

/** The classes of Auria and Borea at their crossings, and variants (PROJ-13 AC-11 to AC-13). */
class ExampleClassesTest {

  private static final String CODE_LIST =
      "http://inspire.ec.europa.eu/codelist/FunctionalRoadClassValue";

  @TempDir Path dir;

  private Run run() throws Exception {
    return Crossings.run(dir, Given.published().withCodeList(CODE_LIST));
  }

  private static Map<String, String> details(int comparable, int equal) {
    return Map.of(
        "comparableCrossings",
        Integer.toString(comparable),
        "crossings",
        "10",
        "equalClassCrossings",
        Integer.toString(equal));
  }

  private static void replace(Path file, String old, String other) throws Exception {
    String text = Files.readString(file);
    assertThat(text).containsOnlyOnce(old);
    Files.writeString(file, text.replace(old, other));
  }

  /** AC-11: crossing 4, where the roads are 15 m apart, is comparable. */
  @Test
  void onlyCrossing7OfVersion1IsNotComparable() throws Exception {
    TwoCountries.together(dir, "1");
    Run run = run();
    assertThat(run.value()).isEqualTo("0.9");
    assertThat(run.details()).isEqualTo(details(9, 9));
    assertThat(run.gaps()).hasSize(1);
    assertThat(run.gaps().getFirst())
        .matches("CLASS_NOT_EXPLAINED 7 \\| borea borea/borea-roads.gpkg STR_ABS \\d+ code 99");
  }

  /** AC-11. */
  @Test
  void version2IsComparableEverywhere() throws Exception {
    TwoCountries.together(dir, "2");
    Run run = run();
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.details()).isEqualTo(details(10, 10));
    assertThat(run.gaps()).isEmpty();
    assertThat(run.hints()).noneMatch(hint -> hint.startsWith("CLASS_DIFFERS"));
  }

  /** AC-12. */
  @Test
  void differentClassesAreOnlyAHint() throws Exception {
    TwoCountries.together(dir, "2");
    replace(
        dir.resolve("borea/dataset-description.json"),
        "\"4\": \"thirdClass\"",
        "\"4\": \"fourthClass\"");
    Run run = run();
    assertThat(run.value()).isEqualTo("1");
    assertThat(run.details()).isEqualTo(details(10, 8));
    assertThat(run.gaps()).isEmpty();
    List<String> differs =
        run.hints().stream().filter(hint -> hint.startsWith("CLASS_DIFFERS")).toList();
    assertThat(differs).hasSize(2);
    assertThat(differs.get(0)).startsWith("CLASS_DIFFERS 2 | auria ");
    assertThat(differs.get(1)).startsWith("CLASS_DIFFERS 9 | auria ");
    assertThat(differs)
        .allMatch(hint ->
            hint.matches(
                ".* is …\\S*FunctionalRoadClassValue/thirdClass \\| borea .* is"
                    + " …\\S*FunctionalRoadClassValue/fourthClass"));
  }

  /** AC-13: the object with the class no longer names the link. */
  @Test
  void aLinkWithoutAClassIsNamed() throws Exception {
    TwoCountries.together(dir, "2");
    String link = TwoCountries.linkAt("auria", "2", 5);
    Path gml = dir.resolve("auria/auria-roads.gml");
    String text = Files.readString(gml);
    int classes = text.indexOf("<tn-ro:FunctionalRoadClass ");
    String reference = "<net:element xlink:href=\"#" + link + "\"/>";
    int at = text.indexOf(reference, classes);
    while (text.lastIndexOf("gml:id=\"", at)
        != text.lastIndexOf("gml:id=\"AU.FunctionalRoadClass.", at)) {
      at = text.indexOf(reference, at + 1);
    }
    Files.writeString(gml, text.substring(0, at) + text.substring(at + reference.length()));
    Run run = run();
    assertThat(run.value()).isEqualTo("0.9");
    assertThat(run.details()).isEqualTo(details(9, 9));
    assertThat(run.gaps())
        .containsExactly("CLASS_MISSING 5 | auria auria/auria-roads.gml tn-ro:RoadLink " + link);
  }
}
