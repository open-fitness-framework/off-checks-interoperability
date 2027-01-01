package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.core.Validation;
import org.openfitnessframework.off.core.Violation;
import org.openfitnessframework.off.core.ViolationCode;
import org.openfitnessframework.off.core.json.JsonLimits;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.engine.spi.CheckContext;

/**
 * Finds and reads the dataset descriptions of a snapshot with the model files they name. All errors
 * of all files are reported at once. For one run and one thread; it opens only files that the
 * engine lists.
 */
public final class DescriptionReader {

  /** The exact name of a description. */
  public static final String FILE_NAME = "dataset-description.json";

  /** The largest description or model file: 1 MiB. */
  static final int MAX_BYTES = 1 << 20;

  /** A document of 1 MiB cannot have more of anything else than its size. */
  private static final JsonLimits LIMITS =
      new JsonLimits(MAX_BYTES, 64, MAX_BYTES, 1_000, MAX_BYTES, MAX_BYTES);

  private static final byte[] BYTE_ORDER_MARK = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

  private final Path snapshot;
  private final Set<String> files;
  private final Errors errors = new Errors();
  private final Map<String, Optional<ModelReader.Draft>> models = new HashMap<>();

  private DescriptionReader(Path snapshot, List<String> files) {
    this.snapshot = snapshot;
    this.files = new HashSet<>(files);
  }

  /**
   * Reads the descriptions of a snapshot.
   *
   * @param context the input of the check
   * @return the datasets, or the errors
   * @throws IOException if a file cannot be read from the disk; the check lets it pass, so that the
   *     engine records {@code CHECK_FAILED}
   */
  public static DescriptionResult read(CheckContext context) throws IOException {
    try {
      return new DescriptionReader(context.snapshot(), context.files()).read();
    } catch (UncheckedIOException e) {
      throw Objects.requireNonNull(e.getCause());
    }
  }

  private DescriptionResult read() {
    List<String> folders =
        files.stream().filter(f -> name(f).equals(FILE_NAME)).map(f -> folder(f)).sorted().toList();
    if (folders.isEmpty()) {
      missing();
      return errors.result();
    }
    Set<String> all = new HashSet<>(folders);
    List<Dataset> datasets = new ArrayList<>();
    for (String folder : folders) {
      String file = in(folder, FILE_NAME);
      String outer = outer(folder, all);
      if (outer != null) {
        errors.add(Rule.NESTED, file, Node.ROOT, Part.name(folder), Part.name(outer));
      }
      JsonValue json = json(file);
      if (json != null) {
        Dataset dataset =
            new DatasetReader(new Source(file, errors), folder, files::contains, this::model)
                .read(json);
        if (dataset != null && errors.isEmpty()) {
          datasets.add(dataset);
        }
      }
    }
    return errors.isEmpty() ? new ValidDescription(datasets) : errors.result();
  }

  private void missing() {
    if (files.isEmpty()) {
      String file = String.valueOf(snapshot.getFileName());
      errors.add(Rule.NO_DESCRIPTION_IN_SINGLE_FILE, file, Node.ROOT);
      return;
    }
    Optional<String> similar = files.stream().filter(f -> isSimilar(name(f))).sorted().findFirst();
    if (similar.isPresent()) {
      String expected = in(folder(similar.get()), FILE_NAME);
      errors.add(Rule.NO_DESCRIPTION_BUT_SIMILAR, expected, Node.ROOT, Part.name(similar.get()));
    } else {
      errors.add(Rule.NO_DESCRIPTION, FILE_NAME, Node.ROOT);
    }
  }

  private static String name(String file) {
    return file.substring(file.lastIndexOf('/') + 1);
  }

  private static String folder(String file) {
    int end = file.lastIndexOf('/');
    return end < 0 ? "." : file.substring(0, end);
  }

  private static String in(String folder, String name) {
    return folder.equals(".") ? name : folder + "/" + name;
  }

  /** The closest dataset folder around a folder. */
  private static @Nullable String outer(String folder, Set<String> all) {
    String outer = folder;
    while (!outer.equals(".")) {
      outer = folder(outer);
      if (all.contains(outer)) {
        return outer;
      }
    }
    return null;
  }

  /** Whether a file name differs only in case, punctuation or at most two other characters. */
  private static boolean isSimilar(String name) {
    return name.length() <= 2 * FILE_NAME.length() && distance(plain(name), plain(FILE_NAME)) <= 2;
  }

  private static String plain(String name) {
    return name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
  }

  /** The number of characters to insert, delete or replace (Levenshtein). */
  private static int distance(String a, String b) {
    int[] row = new int[b.length() + 1];
    Arrays.setAll(row, i -> i);
    for (int i = 1; i <= a.length(); i++) {
      int diagonal = row[0];
      row[0] = i;
      for (int j = 1; j <= b.length(); j++) {
        int replaced = diagonal + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
        diagonal = row[j];
        row[j] = Math.min(replaced, 1 + Math.min(row[j], row[j - 1]));
      }
    }
    return row[b.length()];
  }

  /** A model is read once, however many object types use it. */
  private ModelReader.@Nullable Draft model(String file) {
    Optional<ModelReader.Draft> known = models.get(file);
    if (known == null) {
      JsonValue json = json(file);
      known =
          json == null
              ? Optional.empty()
              : Optional.ofNullable(ModelReader.read(new Source(file, errors), json));
      models.put(file, known);
    }
    return known.orElse(null);
  }

  /** The content of a file as strict JSON, or {@code null} after an error. */
  private @Nullable JsonValue json(String file) {
    byte[] bytes;
    try (InputStream in = Files.newInputStream(snapshot.resolve(file))) {
      bytes = in.readNBytes(MAX_BYTES + 1);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return parse(bytes, file, errors);
  }

  /** The content of a file as strict JSON, or {@code null} after an error. */
  static @Nullable JsonValue parse(byte[] bytes, String file, Errors errors) {
    if (bytes.length > MAX_BYTES) {
      errors.add(Rule.LIMIT_BYTES, file, Node.ROOT);
      return null;
    }
    int mark = BYTE_ORDER_MARK.length;
    if (bytes.length >= mark && Arrays.equals(bytes, 0, mark, BYTE_ORDER_MARK, 0, mark)) {
      bytes = Arrays.copyOfRange(bytes, mark, bytes.length);
    }
    Validation<JsonValue> json = OffJson.parse(bytes, LIMITS);
    if (json.isValid()) {
      return json.value();
    }
    for (Violation violation : json.violations()) {
      Rule rule = rule(violation.code());
      if (violation.position() == null
          || rule == Rule.DUPLICATE_MEMBER
          || rule == Rule.LIMIT_JSON) {
        errors.addAt(rule, file, violation.pointer());
      } else {
        errors.addAt(rule, file, violation.position());
      }
    }
    return null;
  }

  private static Rule rule(ViolationCode code) {
    return switch (code) {
      case DUPLICATE_MEMBER -> Rule.DUPLICATE_MEMBER;
      case INVALID_ENCODING -> Rule.ENCODING;
      case RESOURCE_LIMIT -> Rule.LIMIT_JSON;
      default -> Rule.SYNTAX;
    };
  }
}
