package org.openfitnessframework.off.checks.interoperability.documentation.internal;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Data;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.ObjectTypeView;
import org.openfitnessframework.off.checks.interoperability.description.internal.CodeList;
import org.openfitnessframework.off.checks.interoperability.description.internal.Element;
import org.openfitnessframework.off.checks.interoperability.description.internal.Model;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;
import org.openfitnessframework.off.checks.interoperability.e2e.InspireRoads;

/** The texts of the road core model say more than the names (PROJ-23 AC-2). */
class RoadCoreWordingTest {

  @TempDir Path dir;

  private List<ObjectType> types() {
    return Data.view(InspireRoads.create(dir, "4.0")).objectTypes().stream()
        .map(ObjectTypeView::description)
        .toList();
  }

  @Test
  void everythingInTheModelsIsExplained() {
    for (ObjectType type : types()) {
      Model model = type.model().orElseThrow();
      assertThat(model.language()).contains("en");
      assertThat(Wording.of(model.title(), model.description(), List.of(type.source())))
          .isEqualTo(Wording.EXPLAINS);
      assertThat(model.description()).isPresent();
      for (Element element : model.elements()) {
        assertThat(element.title()).isPresent();
        assertThat(Wording.of(Optional.empty(), element.description(), List.of(element.name())))
            .as(element.name())
            .isEqualTo(Wording.EXPLAINS);
        for (CodeList.Code code : element.codes().map(CodeList::codes).orElse(List.of())) {
          assertThat(code.title()).isPresent();
          assertThat(Wording.of(Optional.empty(), code.description(), List.of(code.value())))
              .as(code.value())
              .isEqualTo(Wording.EXPLAINS);
        }
      }
    }
  }
}
