package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.regex.Pattern;

/** The form of addresses. They are only compared, never opened. */
final class Addresses {

  private static final String CHARACTERS = "[^\\s\\p{Cntrl}<>\"{}|\\\\^`]+";
  private static final Pattern ADDRESS = Pattern.compile("[A-Za-z][A-Za-z0-9+.-]*:" + CHARACTERS);
  private static final Pattern HTTP = Pattern.compile("(?i:https?)://[^/?#:]" + CHARACTERS);
  private static final Pattern EPSG =
      Pattern.compile("http://www\\.opengis\\.net/def/crs/EPSG/0/[0-9]+");

  private Addresses() {}

  static boolean isAddress(String text) {
    return ADDRESS.matcher(text).matches();
  }

  static boolean isHttp(String text) {
    return isAddress(text) && HTTP.matcher(text).matches();
  }

  static boolean isEpsg(String text) {
    return EPSG.matcher(text).matches();
  }
}
