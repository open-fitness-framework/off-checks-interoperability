package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TimeZone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.e2e.ParksAndTrees;

/** The example of parks and trees, once as GeoPackage and once as GML (AC-22, AC-23). */
class ExampleViewTest {

  @TempDir Path dir;

  /** An element without its name and the names in it. */
  private record Plain(
      List<String> explanations,
      boolean found,
      Counts counts,
      Map<GeometryType, Long> geometries,
      List<SystemCount> systems) {}

  private static List<String> explanations(List<Element> elements) {
    return elements.stream()
        .map(e -> e.kind() + "|" + e.title().orElse("") + "|" + e.description().orElse(""))
        .toList();
  }

  /** All elements but those that exist only in GML because they contain described ones. */
  private static List<Plain> elements(ObjectTypeView type) {
    List<String> containers =
        type.elements().stream().flatMap(e -> e.container().stream()).toList();
    return type.elements().stream()
        .filter(e -> !containers.contains(e.name()))
        .map(e ->
            new Plain(
                explanations(e.explanations().stream().map(Explanation::element).toList()),
                e.found(),
                e.counts(),
                e.geometries(),
                e.systems()))
        .toList();
  }

  private static List<String> values(ObjectTypeView type) {
    return type.values().stream()
        .map(v ->
            explanations(List.of(v.element()))
                + " "
                + v.addition()
                + v.counts()
                + v.codes().stream().map(c -> c.objects() + "=" + c.target()).toList())
        .toList();
  }

  @Test
  void bothFormatsGiveTheSameView() {
    List<DatasetView> views = Data.views(ParksAndTrees.create(dir));
    DatasetView geoPackage = views.get(0);
    DatasetView gml = views.get(1);

    assertThat(geoPackage.hints()).isEmpty();
    assertThat(gml.hints()).isEmpty();
    for (int i = 0; i < 3; i++) {
      ObjectTypeView a = geoPackage.objectTypes().get(i);
      ObjectTypeView b = gml.objectTypes().get(i);
      assertThat(a.objects()).isEqualTo(b.objects()).isEqualTo(i == 0 ? 1 : 3);
      assertThat(elements(a)).isEqualTo(elements(b)).hasSizeGreaterThan(3);
      assertThat(values(a)).isEqualTo(values(b)).isNotEmpty();
      assertThat(a.elements()).allMatch(ElementView::described);
      assertThat(b.elements()).allMatch(ElementView::described);
    }
  }

  @Test
  void theTreesHaveComposedLinkedAndMappedValues() {
    for (DatasetView view : Data.views(ParksAndTrees.create(dir))) {
      ObjectTypeView trees = view.objectTypes().get(1);
      Counts all = new Counts(3, 0, 0);
      assertThat(Data.value(trees, "treeId").counts()).isEqualTo(all);
      assertThat(Data.value(trees, "condition").counts()).isEqualTo(all);
      assertThat(Data.value(trees, "condition").codes())
          .extracting(CodeCount::target)
          .containsExactly(Optional.of("1"), Optional.of("3"), Optional.of("2"));
      assertThat(Data.value(trees, "species").codes())
          .extracting(CodeCount::target)
          .containsExactly(
              Optional.of("https://example.org/trees/oak"),
              Optional.of("https://example.org/trees/lime"),
              Optional.empty());
      assertThat(trees.elements())
          .filteredOn(e -> !e.geometries().isEmpty())
          .singleElement()
          .satisfies(e -> {
            assertThat(e.geometries()).containsExactly(Map.entry(GeometryType.POINT, 3L));
            assertThat(e.systems()).containsExactly(new SystemCount(OptionalInt.of(25832), 3));
          });
      assertThat(Data.identifiers(view, 1, "treeId"))
          .hasSize(3)
          .first()
          .asString()
          .endsWith(
              "1 WITH_VALUE ["
                  + (view.description().path().equals("gml") ? "West/1]" : "East/T1]"));
    }
  }

  @Test
  void theViewIsTheSameInEveryRunAndPlace() {
    ParksAndTrees.create(dir);
    List<DatasetView> first = Data.views(dir);
    Locale locale = Locale.getDefault();
    TimeZone zone = TimeZone.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("tr-TR-u-nu-arab"));
      TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"));
      assertThat(Data.views(dir)).isEqualTo(first).hasToString(first.toString());
    } finally {
      Locale.setDefault(locale);
      TimeZone.setDefault(zone);
    }
  }
}
