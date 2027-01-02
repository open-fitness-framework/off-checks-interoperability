package org.openfitnessframework.off.checks.interoperability.example;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.definition.internal.CompiledSchema;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.EngineValidation;
import org.openfitnessframework.off.engine.order.Order;
import org.w3c.dom.Element;

/**
 * Credits, map, README, guide and orders (PROJ-9 AC-18 to AC-20, PROJ-10 AC-6, PROJ-14 AC-13 to
 * AC-16). The commands run in {@code ReadmeIT}.
 */
class DocumentsTest {

  private static final Path README = Path.of("README.md");
  private static final Path EXAMPLES = RoadExamples.ROADS.resolve("README.md");
  private static final Path GUIDE = Path.of("docs/cross-border.md");
  private static final Pattern LINK = Pattern.compile("\\]\\(([^)#\\s]+)[^)]*\\)");
  private static final Pattern ADDRESS =
      Pattern.compile(
          "https://raw\\.githubusercontent\\.com/open-fitness-framework/off-checks-interoperability"
              + "/v([^/]+)/([^)\\s]+)");
  private static final Pattern JSON = Pattern.compile("```json\n(.*?)```", Pattern.DOTALL);

  private static JsonObject json(String text) {
    return (JsonObject) OffJson.parse(text.getBytes(StandardCharsets.UTF_8)).value();
  }

  @Test
  void theSourcesAreNamedAsTheyAskFor() throws Exception {
    for (Path file : List.of(EXAMPLES, RoadExamples.ROADS.resolve("NOTICE"))) {
      assertThat(Files.readString(file).replaceAll("\\s+", " "))
          .as(file.toString())
          .contains("invented")
          .contains("© ČÚZK", "https://atom.cuzk.gov.cz/Data50/Data50.xml")
          .containsPattern("Datenquelle: \\[?gip\\.gv\\.at")
          .contains("https://www.gip.gv.at")
          .contains("CC BY 4.0", "https://creativecommons.org/licenses/by/4.0/")
          .contains("mirrored from east to west")
          .contains("added by this project and say nothing about the data of the sources");
    }
  }

  @Test
  void theMapShowsNetworksBorderCrossingsAndClasses() throws Exception {
    Element map = Published.document(RoadExamples.ROADS.resolve("map.svg")).getDocumentElement();
    List<String> texts =
        Published.elements(map, "http://www.w3.org/2000/svg", "text").stream()
            .map(Element::getTextContent)
            .toList();
    assertThat(texts)
        .contains("1", "2", "3", "4", "5", "6", "7", "8", "9", "10")
        .contains("Auria", "Borea", "Border", "Crossing")
        .containsAll(Auria.CLASSES)
        // nothing else but title, subtitle and the words of the legend
        .hasSize(10 + 4 + 2 + Auria.CLASSES.size() + 2 + 3);
    assertThat(Files.readString(EXAMPLES)).contains("](map.svg)");
  }

  @Test
  void theReadmeIsShortAndItsLinksLeadSomewhere() throws Exception {
    assertThat(Files.readAllLines(README)).hasSizeLessThan(180);
    assertThat(Files.readAllLines(GUIDE)).hasSizeLessThanOrEqualTo(120);
    assertThat(Files.readString(README)).contains("](docs/cross-border.md)");
    for (Path file : List.of(README, EXAMPLES, GUIDE)) {
      Matcher link = LINK.matcher(Files.readString(file));
      while (link.find()) {
        String target = link.group(1);
        if (!target.startsWith("https://")) {
          assertThat(file.toAbsolutePath().resolveSibling(target)).as(target).exists();
        }
      }
    }
  }

  @Test
  void theReadmeHasTheAddressOfEveryExampleFile() throws Exception {
    List<String> paths = new ArrayList<>();
    Set<String> versions = new HashSet<>();
    Matcher address = ADDRESS.matcher(Files.readString(README));
    while (address.find()) {
      versions.add(address.group(1));
      paths.add(address.group(2));
    }
    List<String> files = new ArrayList<>();
    for (String dataset : List.of("auria/1", "auria/2", "borea/1", "borea/2")) {
      try (Stream<Path> found = Files.walk(RoadExamples.ROADS.resolve(dataset))) {
        found
            .filter(Files::isRegularFile)
            .map(f -> RoadExamples.ARTIFACTS.relativize(f).toString().replace('\\', '/'))
            .forEach(f -> files.add("artifacts/" + f));
      }
    }
    assertThat(paths).containsExactlyInAnyOrderElementsOf(files);
    assertThat(versions).as("one version in all addresses").hasSize(1);
  }

  /** PROJ-14 AC-13: every file of both countries with its path in an order. */
  @Test
  void theExamplesShowTheAddressesForAnOrder() throws Exception {
    String examples = Files.readString(EXAMPLES);
    assertThat(examples).contains("## Both countries together").doesNotContain("follow later");
    Pattern row = Pattern.compile("^\\| `((auria|borea)/([^`]+))` \\|(.*)\\|$", Pattern.MULTILINE);
    List<String> paths = new ArrayList<>();
    Matcher rows = row.matcher(examples);
    while (rows.find()) {
      paths.add(rows.group(1));
      String base = "artifacts/examples/roads/" + rows.group(2);
      assertThat(ADDRESS.matcher(rows.group(4)).results().map(a -> a.group(2)))
          .containsExactly(base + "/1/" + rows.group(3), base + "/2/" + rows.group(3));
    }
    assertThat(paths).hasSize(8).allSatisfy(path -> assertThat(examples).contains(path));
    assertThat(versions(README, EXAMPLES)).as("one version in all addresses").hasSize(1);
  }

  private static Set<String> versions(Path... files) throws Exception {
    Set<String> versions = new HashSet<>();
    for (Path file : files) {
      ADDRESS.matcher(Files.readString(file)).results().forEach(a -> versions.add(a.group(1)));
    }
    return versions;
  }

  /** PROJ-14 AC-14: in the format of the engine, with addresses that lead to these files. */
  @ParameterizedTest
  @CsvSource({"1, 1", "2, 1", "1, 2", "2, 2"})
  void everyOrderIsCompleteAndItsAddressesAreFiles(String auria, String borea) throws Exception {
    Path file = RoadExamples.ORDERS.resolve("auria-" + auria + "-borea-" + borea + ".json");
    EngineValidation<Order> read = Order.read(Files.readAllBytes(file), RoadExamples.ORDERS);
    assertThat(read.violations()).isEmpty();
    Order order = read.value();
    assertThat(order.profile())
        .isEqualTo(
            new ArtifactRef(
                RoadExamples.CROSS_BORDER_ROADS_ID,
                Digests.sha256(Files.readAllBytes(RoadExamples.CROSS_BORDER_ROADS))));

    Map<String, String> files = new HashMap<>();
    JsonObject location =
        (JsonObject)
            member((JsonObject) member(json(Files.readString(file)), "snapshot"), "location");
    for (JsonValue entry : ((JsonArray) member(location, "files")).elements()) {
      JsonObject part = (JsonObject) entry;
      Matcher address = ADDRESS.matcher(((JsonString) member(part, "url")).value());
      assertThat(address.matches()).isTrue();
      assertThat(Path.of(address.group(2))).isRegularFile();
      files.put(((JsonString) member(part, "path")).value(), address.group(2));
    }
    Map<String, String> expected = new HashMap<>();
    for (String dataset : List.of("auria/" + auria, "borea/" + borea)) {
      Path folder = RoadExamples.ROADS.resolve(dataset);
      try (Stream<Path> found = Files.walk(folder)) {
        found
            .filter(Files::isRegularFile)
            .map(f -> folder.relativize(f).toString().replace('\\', '/'))
            .forEach(path ->
                expected.put(
                    dataset.substring(0, 6) + path,
                    "artifacts/examples/roads/" + dataset + "/" + path));
      }
    }
    assertThat(files).hasSize(8).isEqualTo(expected);
    assertThat(versions(README, file)).as("the version of the README").hasSize(1);
  }

  @Test
  void thereAreNoOtherOrders() throws Exception {
    try (Stream<Path> orders = Files.list(RoadExamples.ORDERS)) {
      assertThat(orders).hasSize(4);
    }
  }

  private static JsonValue member(JsonObject object, String name) {
    return Objects.requireNonNull(object.members().get(name), name);
  }

  @Test
  void theDescriptionInTheReadmeIsValid() throws Exception {
    Matcher example = JSON.matcher(Files.readString(README));
    assertThat(example.find()).isTrue();
    CompiledSchema schema =
        CompiledSchema.compile(
                json(
                    Files.readString(
                        RoadExamples.ARTIFACTS.resolve("schemas/dataset-description-0.1.json"))),
                "")
            .value();
    assertThat(schema.validate(json(example.group(1)), "")).isEmpty();
  }
}
