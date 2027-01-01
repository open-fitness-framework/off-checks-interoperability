package org.openfitnessframework.off.checks.interoperability.example;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.openfitnessframework.off.core.definition.internal.CompiledSchema;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.OffJson;
import org.w3c.dom.Element;

/** Credits, map and README (PROJ-9 AC-18 to AC-20). The commands run in {@code ReadmeIT}. */
class DocumentsTest {

  private static final Path README = Path.of("README.md");
  private static final Path EXAMPLES = RoadExamples.ROADS.resolve("README.md");
  private static final Pattern LINK = Pattern.compile("\\]\\(([^)#\\s]+)[^)]*\\)");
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
    assertThat(Files.readAllLines(README)).hasSizeLessThanOrEqualTo(150);
    for (Path file : List.of(README, EXAMPLES)) {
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
