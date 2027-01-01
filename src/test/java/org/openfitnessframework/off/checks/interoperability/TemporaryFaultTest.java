package org.openfitnessframework.off.checks.interoperability;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TemporaryFaultTest {

  @Test
  void onlyOneBranch() {
    assertThat(TemporaryFault.bothPositive(1, 1)).isTrue();
  }
}
