package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** When a text says more than a name (AC-4). */
class WordingTest {

  @ParameterizedTest
  @CsvSource(
      nullValues = "-",
      value = {
        "-, -, NOTHING",
        "'...', '—', NOTHING",
        "Width, -, REPEATS",
        "' w i_D-t h! ', -, REPEATS",
        "Width, WIDTH, REPEATS",
        "-, width, REPEATS",
        "Width, Width of the carriageway, EXPLAINS",
        "-, Width of the carriageway, EXPLAINS",
        "Breadth, -, EXPLAINS",
        // the title explains, so it does not matter that the description repeats it
        "Breadth, breadth, EXPLAINS",
        "Width, '...', REPEATS",
        "STRASSE, -, REPEATS",
        "'Cafe\u0301', -, REPEATS",
        "宽度, -, EXPLAINS"
      })
  void comparesOnlyLettersAndDigits(String title, String description, Wording expected) {
    assertThat(
            Wording.of(
                Optional.ofNullable(title),
                Optional.ofNullable(description),
                List.of("width", "straße", "café")))
        .isEqualTo(expected);
  }

  @Test
  void theLanguageOfTheSystemChangesNothing() {
    Locale before = Locale.getDefault();
    try {
      Locale.setDefault(Locale.forLanguageTag("tr"));
      assertThat(Wording.of(Optional.of("WIDTH"), Optional.empty(), List.of("width")))
          .isEqualTo(Wording.REPEATS);
    } finally {
      Locale.setDefault(before);
    }
  }
}
