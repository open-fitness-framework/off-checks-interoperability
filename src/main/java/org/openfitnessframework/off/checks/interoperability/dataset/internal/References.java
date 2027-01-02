package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.ByteArrayOutputStream;
import java.util.regex.Pattern;

/** Which object a reference in GML names. Nothing is opened. */
final class References {

  private static final Pattern WEB = Pattern.compile("(?i)https?://.*", Pattern.DOTALL);
  private static final Pattern ABSOLUTE =
      Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*:.*", Pattern.DOTALL);

  private References() {}

  /**
   * The name of the object: the text after the last {@code #}. Without one it is the parameter
   * {@code ID} of a web address, and otherwise the whole text.
   *
   * @param reference the reference, without spaces around it
   * @param file the path of the file that has it
   * @return the name; empty if it names nothing, or something in another file next to this one
   */
  static String name(String reference, String file) {
    int hash = reference.indexOf('#');
    if (hash >= 0) {
      String document = reference.substring(0, hash);
      boolean isHere =
          document.isEmpty() || ABSOLUTE.matcher(document).matches() || isFile(document, file);
      return isHere ? reference.substring(reference.lastIndexOf('#') + 1) : "";
    }
    int query = reference.indexOf('?');
    if (query >= 0 && WEB.matcher(reference).matches()) {
      for (String parameter : reference.substring(query + 1).split("&", -1)) {
        int equals = parameter.indexOf('=');
        if (equals >= 0 && decode(parameter.substring(0, equals), true).equalsIgnoreCase("id")) {
          return decode(parameter.substring(equals + 1), true);
        }
      }
    }
    return reference;
  }

  /**
   * The name of an object that may also be in another file: the same as {@link #name}, but the text
   * after the last {@code #} counts whatever is before it.
   *
   * @param reference the reference, without spaces around it
   * @param file the path of the file that has it
   * @return the name; empty if it names nothing
   */
  static String target(String reference, String file) {
    int hash = reference.lastIndexOf('#');
    return hash >= 0 ? reference.substring(hash + 1) : name(reference, file);
  }

  private static boolean isFile(String document, String file) {
    String name = document.startsWith("./") ? document.substring(2) : document;
    return decode(name, false).equals(file.substring(file.lastIndexOf('/') + 1));
  }

  /** Replaces {@code %} with two digits by its byte in UTF-8; anything else stays as it is. */
  private static String decode(String text, boolean isQuery) {
    ByteArrayOutputStream bytes = new ByteArrayOutputStream(text.length());
    byte[] source = text.getBytes(UTF_8);
    for (int i = 0; i < source.length; i++) {
      int high = source[i] == '%' && i + 2 < source.length ? digit(source[i + 1]) : -1;
      int low = high < 0 ? -1 : digit(source[i + 2]);
      if (low >= 0) {
        bytes.write(high * 16 + low);
        i += 2;
      } else {
        bytes.write(isQuery && source[i] == '+' ? ' ' : source[i]);
      }
    }
    return bytes.toString(UTF_8);
  }

  private static int digit(byte b) {
    return Character.digit((char) b, 16);
  }
}
