package org.openfitnessframework.off.checks.interoperability;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class InteroperabilityChecksInfoTest {

  @Test
  void tracksTheSpecificationDraft() {
    assertThat(InteroperabilityChecksInfo.SPEC_VERSION).isEqualTo("0.3-draft");
  }
}
