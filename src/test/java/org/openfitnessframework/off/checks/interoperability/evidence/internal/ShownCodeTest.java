package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** The only value from the data that evidence can show (PROJ-8 AC-12, EC-7). */
class ShownCodeTest {

  private static String shown(String code) {
    return ShownCode.of(() -> true, code).text();
  }

  @Test
  void onlyAnElementWithCodesCanShowOne() {
    assertThatThrownBy(() -> ShownCode.of(() -> false, "99"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageNotContaining("99");
  }

  @Test
  void upToFiftyCharactersStayAsTheyAre() {
    assertThat(shown("99")).isEqualTo("99");
    assertThat(shown("x".repeat(50))).isEqualTo("x".repeat(50));
    assertThat(shown("😀".repeat(50))).isEqualTo("😀".repeat(50));
  }

  @Test
  void aLongerCodeIsCutAtItsEndAndNeverInsideACharacter() {
    assertThat(shown("x".repeat(51))).isEqualTo("x".repeat(49) + "…");
    assertThat(shown("😀".repeat(60))).isEqualTo("😀".repeat(49) + "…");
  }

  @Test
  void aLongerAddressIsCutAtItsBeginning() {
    for (String start : new String[] {"http:", "https:", "urn:", "HTTPS:"}) {
      assertThat(shown(start + "😀".repeat(60) + "/oak")).isEqualTo("…" + "😀".repeat(45) + "/oak");
    }
    assertThat(shown("https" + "x".repeat(60))).startsWith("https").endsWith("…");
  }
}
