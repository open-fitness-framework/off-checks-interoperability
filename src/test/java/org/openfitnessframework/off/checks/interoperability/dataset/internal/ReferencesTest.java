package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Which object a reference in GML names (PROJ-23 AC-22, EC-11). */
class ReferencesTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      emptyValue = "",
      value = {
        "#RoadLink_1 | RoadLink_1",
        "https://example.org/wfs?service=WFS&ID=RoadLink_1#RoadLink_1 | RoadLink_1",
        "https://example.org/wfs?service=WFS&ID=RoadLink_1 | RoadLink_1",
        "RoadLink_1 | RoadLink_1",
        // the last # counts
        "https://example.org/a#b#c | c",
        "urn:x:y#z | z",
        // the parameter: any case, decoded, the first one
        "http://example.org/wfs?iD=a%20b+c&id=d | a b c",
        "HTTPS://example.org/?%49D=%C3%A4 | ä",
        "https://example.org/?ID= | ''",
        "https://example.org/?ID=100%&x=1 | 100%",
        "https://example.org/?ID=%zz%4 | %zz%4",
        // no such parameter, or no web address
        "https://example.org/?GRID=1 | https://example.org/?GRID=1",
        "https://example.org/?ID | https://example.org/?ID",
        "https://example.org/id/7 | https://example.org/id/7",
        "urn:x?ID=7 | urn:x?ID=7",
        "a?ID=7 | a?ID=7",
        // the own file by its relative name, and others
        "my%20roads.gml#a | a",
        "./my roads.gml#a | a",
        "other.gml#a | ''",
        "../my roads.gml#a | ''",
        "data/my roads.gml#a | ''",
        // nothing
        "# | ''",
        "https://example.org/wfs?ID=a# | ''",
        "'' | ''"
      })
  void aReferenceNamesOneObject(String reference, String name) {
    assertThat(References.name(reference, "data/my roads.gml")).isEqualTo(name);
  }
}
