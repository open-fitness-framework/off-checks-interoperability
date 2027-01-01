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

  /**
   * The code that a value of the data is without any mapping: exactly a listed code, or, if the
   * codes are only referred to, an address in the vocabulary.
   *
   * @param value the value
   * @return the code, empty if the value is none
   */
  public Optional<String> find(String value) {
    boolean known =
        onlyReferred()
            ? value.startsWith(base()) && value.length() > base().length()
            : codes.stream().anyMatch(c -> c.value().equals(value));
    return known ? Optional.of(value) : Optional.empty();
  }

  /**
   * Whether the model explains a code.
   *
   * @param value the code, or the part after the address of the vocabulary
   * @return {@code true} if it has a title or an explanation
   */
  public boolean explains(String value) {
    return codes.stream()
        .anyMatch(c ->
            c.explained()
                && (c.value().equals(value)
                    || (vocabulary.isPresent() && c.value().equals(base() + value))));
  }

  private String base() {
    String address = vocabulary.orElse("");
    return address.endsWith("/") ? address : address + "/";
  }
}
