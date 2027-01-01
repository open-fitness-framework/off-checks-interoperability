package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;
import java.util.Optional;

/**
 * The codes of a property.
 *
 * @param codes the codes the model lists, in the order of the file; empty if it only refers to them
 * @param vocabulary the address of the vocabulary ({@code x-ogc-codelistUri}), never opened
 */
public record CodeList(List<Code> codes, Optional<String> vocabulary) {

  /** Copies the list. */
  public CodeList {
    codes = List.copyOf(codes);
  }

  /**
   * One code.
   *
   * @param value the code; a number in its shortest form
   * @param title its title, empty if the model does not explain it
   * @param description its explanation, empty if the model does not explain it
   */
  public record Code(String value, Optional<String> title, Optional<String> description) {

    /**
     * Whether the model says anything about the code.
     *
     * @return {@code false} for a code that is only listed
     */
    public boolean explained() {
      return title.isPresent() || description.isPresent();
    }
  }

  /**
   * Whether the model names only the address of the vocabulary, so that the codes are not known.
   *
   * @return {@code true} without any listed code
   */
  public boolean onlyReferred() {
    return codes.isEmpty() && vocabulary.isPresent();
  }
}
