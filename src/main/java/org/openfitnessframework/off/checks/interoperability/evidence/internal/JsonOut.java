package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonBoolean;
import org.openfitnessframework.off.core.json.JsonNull;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;

/**
 * A minimal streaming JSON writer with two-space indentation and a fixed member order, so that the
 * same content always gives the same bytes. It does not check the structure; its callers do.
 */
final class JsonOut {

  private static final HexFormat HEX = HexFormat.of();

  private final Writer out;
  private int depth;
  private boolean first = true;
  private boolean afterName;

  /**
   * A writer.
   *
   * @param out the target
   */
  JsonOut(Writer out) {
    this(out, 0);
  }

  /**
   * A writer that begins inside an open structure, to measure a part of a document.
   *
   * @param out the target
   * @param depth how many objects and arrays are open around the part
   */
  JsonOut(Writer out, int depth) {
    this.out = out;
    this.depth = depth;
  }

  /**
   * Begins an object.
   *
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut beginObject() throws IOException {
    value();
    out.write('{');
    depth++;
    first = true;
    return this;
  }

  /**
   * Ends an object.
   *
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut endObject() throws IOException {
    close('}');
    return this;
  }

  /**
   * Begins an array.
   *
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut beginArray() throws IOException {
    value();
    out.write('[');
    depth++;
    first = true;
    return this;
  }

  /**
   * Ends an array.
   *
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut endArray() throws IOException {
    close(']');
    return this;
  }

  /**
   * Writes a member name.
   *
   * @param name the name
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut name(String name) throws IOException {
    separator();
    string(name);
    out.write(": ");
    afterName = true;
    return this;
  }

  /**
   * Writes a string.
   *
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut value(String value) throws IOException {
    value();
    string(value);
    return this;
  }

  /**
   * Writes a number.
   *
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut value(long value) throws IOException {
    value();
    out.write(Long.toString(value));
    return this;
  }

  /**
   * Writes a decimal number in plain notation (no exponent), independent of the locale.
   *
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut value(BigDecimal value) throws IOException {
    value();
    out.write(value.toPlainString());
    return this;
  }

  /**
   * Writes a boolean.
   *
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut value(boolean value) throws IOException {
    value();
    out.write(value ? "true" : "false");
    return this;
  }

  /**
   * Writes any JSON value; the members of objects are sorted, so that equal values give equal
   * bytes.
   *
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut value(JsonValue value) throws IOException {
    switch (value) {
      case JsonObject o -> {
        beginObject();
        for (Map.Entry<String, JsonValue> e : new TreeMap<>(o.members()).entrySet()) {
          name(e.getKey()).value(e.getValue());
        }
        endObject();
      }
      case JsonArray a -> {
        beginArray();
        for (JsonValue element : a.elements()) {
          value(element);
        }
        endArray();
      }
      case JsonString s -> value(s.value());
      case JsonBoolean b -> value(b.value());
      case JsonNumber n -> literal(n.text());
      case JsonNull n -> literal("null");
    }
    return this;
  }

  private void literal(String text) throws IOException {
    value();
    out.write(text);
  }

  /**
   * A member with a string value.
   *
   * @param name the name
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut member(String name, String value) throws IOException {
    return name(name).value(value);
  }

  /**
   * A member with a number value.
   *
   * @param name the name
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut member(String name, long value) throws IOException {
    return name(name).value(value);
  }

  /**
   * A member with a boolean value.
   *
   * @param name the name
   * @param value the value
   * @return this writer
   * @throws IOException if writing fails
   */
  JsonOut member(String name, boolean value) throws IOException {
    return name(name).value(value);
  }

  /**
   * Ends the document with a newline.
   *
   * @throws IOException if writing fails
   */
  void finish() throws IOException {
    out.write('\n');
  }

  private void close(char c) throws IOException {
    depth--;
    if (!first) {
      newline();
    }
    out.write(c);
    first = false;
  }

  private void value() throws IOException {
    if (afterName) {
      afterName = false;
      return;
    }
    if (depth > 0) {
      separator();
    }
  }

  private void separator() throws IOException {
    if (!first) {
      out.write(',');
    }
    first = false;
    newline();
  }

  private void newline() throws IOException {
    out.write('\n');
    for (int i = 0; i < depth; i++) {
      out.write("  ");
    }
  }

  private void string(String s) throws IOException {
    out.write('"');
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      switch (c) {
        case '"' -> out.write("\\\"");
        case '\\' -> out.write("\\\\");
        case '\n' -> out.write("\\n");
        case '\r' -> out.write("\\r");
        case '\t' -> out.write("\\t");
        default -> {
          if (c < 0x20
              || c == 0x2028
              || c == 0x2029
              || (Character.isSurrogate(c) && !paired(s, i))) {
            out.write("\\u" + HEX.toHexDigits(c));
          } else {
            out.write(c);
          }
        }
      }
    }
    out.write('"');
  }

  /** Whether the surrogate at {@code i} is part of a valid pair. */
  private static boolean paired(String s, int i) {
    char c = s.charAt(i);
    if (Character.isHighSurrogate(c)) {
      return i + 1 < s.length() && Character.isLowSurrogate(s.charAt(i + 1));
    }
    return i > 0 && Character.isHighSurrogate(s.charAt(i - 1));
  }
}
