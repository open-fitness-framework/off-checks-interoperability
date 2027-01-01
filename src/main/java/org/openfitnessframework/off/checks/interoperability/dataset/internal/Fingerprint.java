package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * The first 128 bits of a SHA-256 digest: stands for a text where keeping all texts would fill the
 * memory. Nobody can build two texts on purpose that have the same one.
 *
 * @param high the first 64 bits
 * @param low the next 64 bits
 */
public record Fingerprint(long high, long low) {

  /**
   * The fingerprint of a text.
   *
   * @param text the text
   * @return its fingerprint
   */
  public static Fingerprint of(String text) {
    return of(List.of(text));
  }

  /** Of a list of texts, each with its length, so that no two lists look the same. */
  static Fingerprint of(List<String> texts) {
    MessageDigest digest;
    try {
      digest = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("every Java platform has SHA-256", e);
    }
    for (String text : texts) {
      byte[] bytes = text.getBytes(UTF_8);
      digest.update(ByteBuffer.allocate(4).putInt(bytes.length).flip());
      digest.update(bytes);
    }
    ByteBuffer result = ByteBuffer.wrap(digest.digest());
    return new Fingerprint(result.getLong(), result.getLong());
  }
}
