package org.openfitnessframework.off.checks.interoperability.description.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.openfitnessframework.off.checks.interoperability.description.internal.Mistakes.Mistake;

/** Every mistake gives exactly one error at its place (PROJ-4 AC-3 to AC-15, AC-18, AC-19). */
class MistakesTest {

  /** The codes about whole files; they have tests of their own in {@link DescriptionReaderTest}. */
  private static final Set<ErrorCode> WHOLE_FILES =
      Set.of(
          ErrorCode.DESCRIPTION_MISSING, ErrorCode.DESCRIPTION_NESTED, ErrorCode.ENCODING_INVALID);

  @TempDir Path dir;

  static List<Mistake> mistakes() {
    return Mistakes.all();
  }

  @Test
  void theFilesWithoutMistakeAreValid() {
    assertThat(TestData.errors(TestData.full(dir, TestData.FULL, TestData.MODEL))).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("mistakes")
  void oneMistakeGivesOneErrorWithItsPlace(Mistake mistake) {
    List<DescriptionError> errors =
        TestData.errors(TestData.full(dir, mistake.description(), mistake.model()));

    assertThat(errors).hasSize(1);
    DescriptionError error = errors.get(0);
    assertThat(error.code()).isEqualTo(mistake.code());
    assertThat(error.file())
        .isEqualTo(mistake.inModel() ? "tree.json" : DescriptionReader.FILE_NAME);
    String place =
        error.pointer().isPresent()
            ? error.pointer().get()
            : error.line().orElseThrow() + ":" + error.column().orElseThrow();
    assertThat(place).isEqualTo(mistake.place());
    assertThat(error.message()).contains("expected").endsWith(".").doesNotContain("QX7");
    assertThat(error.toString()).startsWith(mistake.code() + " " + error.file());
  }

  @Test
  void everyCodeHasAMistake() {
    Set<ErrorCode> covered =
        mistakes().stream()
            .map(Mistake::code)
            .collect(Collectors.toCollection(() -> EnumSet.copyOf(WHOLE_FILES)));

    assertThat(covered).containsExactlyInAnyOrder(ErrorCode.values());
  }

  @Test
  void theMessageOfAnErrorHoldsNoExplanation() {
    String marker = "zz-marker-7f3a";
    String description =
        TestData.replace(TestData.FULL, "\"title\": \"Sponsor\"", "\"title\": \"" + marker + "\"");
    description = TestData.replace(description, "\"SP\"", "[]");

    List<DescriptionError> errors =
        TestData.errors(TestData.full(dir, description, TestData.MODEL));

    assertThat(errors).hasSize(1);
    assertThat(errors.toString()).doesNotContain(marker);
  }
}
