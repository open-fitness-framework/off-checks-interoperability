package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.io.StringWriter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** What evidence takes from a public list (PROJ-12 AC-11, AC-12). */
class ListedPointTest {

  @ParameterizedTest
  @CsvSource({"a b, 1, 1", "'', 1, 1", "a, 181, 1", "a, 1, -91", "a, NaN, 1", "a, 1, Infinity"})
  void onlyWhatTheFormatAllowsIsTaken(String id, double longitude, double latitude) {
    assertThatIllegalArgumentException().isThrownBy(() -> new ListedPoint(id, longitude, latitude));
  }

  @Test
  void aPositionIsShort() throws Exception {
    StringWriter text = new StringWriter();
    Place.crossing(new ListedPoint("x", 7.12345678949, 1e-300)).write(new JsonOut(text));
    assertThat(text.toString().replaceAll("\\s", ""))
        .isEqualTo("{\"crossing\":{\"id\":\"x\",\"longitude\":7.123456789,\"latitude\":0}}");
  }
}
