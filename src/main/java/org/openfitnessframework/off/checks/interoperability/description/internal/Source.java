package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;

/** One file that is read: its path and where its errors go, with what both kinds of files share. */
record Source(String file, Errors errors) {

  /** The longest title or description, in characters. */
  static final int MAX_TEXT = 10_000;

  /** The member with the prefix of an identifier. */
  static final String PREFIX = "prefix";

  /** The longest prefix of an identifier, in characters. */
  static final int MAX_PREFIX = 200;

  private static final Pattern LANGUAGE = Pattern.compile("[A-Za-z]{2,3}(-[A-Za-z0-9]{1,8})*");

  void error(Rule rule, Node node, Part... parts) {
    errors.add(rule, file, node, parts);
  }

  /** The members of an object, or {@code null} after an error. */
  @Nullable JsonObject object(JsonValue value, Node node, Rule otherwise) {
    if (value instanceof JsonObject object) {
      return object;
    }
    error(otherwise, node);
    return null;
  }

  /** A text that may be missing; another type is an error. */
  @Nullable String text(JsonObject object, String name, Node node, Rule otherwise) {
    JsonValue value = object.members().get(name);
    if (value == null) {
      return null;
    }
    if (value instanceof JsonString text) {
      return text.value();
    }
    error(otherwise, node.member(object, name));
    return null;
  }

  /** A text that counts as missing if it is empty or has only spaces. */
  Optional<String> filled(JsonObject object, String name, Node node, Rule otherwise) {
    return Optional.ofNullable(text(object, name, node, otherwise)).filter(t -> !isBlank(t));
  }

  /** A title or a description. */
  Optional<String> explanation(JsonObject object, String name, Node node, Rule otherwise) {
    String text = text(object, name, node, otherwise);
    if (text != null && text.codePointCount(0, text.length()) > MAX_TEXT) {
      error(Rule.LIMIT_TEXT, node.member(object, name));
      return Optional.empty();
    }
    return Optional.ofNullable(text).filter(t -> !isBlank(t));
  }

  /** The prefix of an identifier. */
  Optional<String> prefix(JsonObject object, Node node) {
    String text = text(object, PREFIX, node, Rule.ID_PREFIX);
    if (text != null && (text.isEmpty() || text.codePointCount(0, text.length()) > MAX_PREFIX)) {
      error(Rule.ID_PREFIX, node.member(object, PREFIX));
      return Optional.empty();
    }
    return Optional.ofNullable(text);
  }

  /** A language tag. */
  @Nullable String language(JsonObject object, String name, Node node, Rule type, Rule form) {
    String tag = text(object, name, node, type);
    if (tag != null && !LANGUAGE.matcher(tag).matches()) {
      error(form, node.member(object, name));
    }
    return tag;
  }

  /** Also spaces that {@link String#isBlank()} does not know, such as the no-break space. */
  static boolean isBlank(String text) {
    return text.codePoints().allMatch(c -> Character.isWhitespace(c) || Character.isSpaceChar(c));
  }

  /** What happens to each member of an object. */
  interface Member {
    void read(String name, JsonValue value, Node node);
  }

  /** Goes through the members in the order of the file. */
  static void each(JsonObject object, Node node, Member member) {
    int i = 0;
    for (Map.Entry<String, JsonValue> e : object.members().entrySet()) {
      member.read(e.getKey(), e.getValue(), node.member(e.getKey(), i++));
    }
  }
}
