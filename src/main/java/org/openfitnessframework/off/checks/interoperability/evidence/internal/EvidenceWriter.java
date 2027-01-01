package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.io.StringWriter;
import java.io.Writer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.FindingGroups.Group;
import org.openfitnessframework.off.core.model.EvidenceRole;
import org.openfitnessframework.off.engine.spi.CheckContext;
import org.openfitnessframework.off.engine.spi.EvidenceFile;

/**
 * Collects what one run of a check found and writes its evidence file: definition, parameters,
 * counts, gaps, hints. The counts are exact however many findings there are; only the first ones
 * are listed. For one run and one thread.
 *
 * <pre>{@code
 * EvidenceWriter evidence = new EvidenceWriter(limits);
 * evidence.met();
 * evidence.gap(Finding.of(Kind.NO_VALUE, Place.file(file).property(name).object(Part.row(7))));
 * return CheckResult.test(outcome).withEvidence(List.of(evidence.write(context)));
 * }</pre>
 */
public final class EvidenceWriter {

  /** The name of the evidence file in the output directory. */
  public static final String FILE_NAME = "evidence.json";

  /** The largest evidence file, the limit of engine and catalogue: 16 MiB. */
  public static final int MAX_BYTES = 16 << 20;

  /** The most occurrences kept in memory and listed, gaps and hints together. */
  public static final int MAX_OCCURRENCES = 10_000;

  /** Room for what the measured document does not contain yet: longer numbers, a longer boolean. */
  private static final int RESERVE = 256;

  private final FindingGroups gaps;
  private final FindingGroups hints;
  private long met;
  private long notAssessable;
  private int listed;

  /**
   * What was assessed.
   *
   * @param total everything there was to assess: met, not assessable and gaps
   * @param met what meets the definition
   * @param notAssessable what could not be judged
   */
  public record Counts(long total, long met, long notAssessable) {

    /** The decimal places of {@link #share()}. */
    private static final int SCALE = 12;

    /**
     * The share of what is met in everything there was to assess, cut off after 12 decimal places.
     *
     * @return a decimal from 0 to 1 without trailing zeros
     * @throws IllegalStateException if there was nothing to assess
     */
    public String share() {
      if (total == 0) {
        throw new IllegalStateException("nothing to assess has no share");
      }
      return BigDecimal.valueOf(met)
          .divide(BigDecimal.valueOf(total), SCALE, RoundingMode.DOWN)
          .stripTrailingZeros()
          .toPlainString();
    }
  }

  /**
   * Evidence without findings.
   *
   * @param limits how much to list
   */
  public EvidenceWriter(EvidenceLimits limits) {
    this.gaps = new FindingGroups(limits);
    this.hints = new FindingGroups(limits);
  }

  /** Counts one that meets the definition. */
  public void met() {
    met(1);
  }

  /**
   * Counts several that meet the definition.
   *
   * @param number how many
   */
  public void met(long number) {
    met += number;
  }

  /** Counts one that cannot be judged. */
  public void notAssessable() {
    notAssessable++;
  }

  /**
   * Counts a gap and lists it if there is room. A gap takes the room of a hint if there is no
   * other.
   *
   * @param gap the gap
   */
  public void gap(Finding gap) {
    gap(gap, 1);
  }

  /**
   * Counts a gap that several have in common and lists it as one occurrence if there is room.
   *
   * @param gap the gap
   * @param number how many have it, at least 1
   * @throws IllegalArgumentException if the number is smaller
   */
  public void gap(Finding gap, long number) {
    if (number < 1) {
      throw new IllegalArgumentException("a gap is one of at least one");
    }
    Finding.Occurrence occurrence = gap.occurrence();
    Group group = gaps.count(gap, number);
    if (group == null) {
      return;
    }
    if (listed == MAX_OCCURRENCES) {
      if (!hints.unlistLast()) {
        gaps.markTruncated();
        return;
      }
      listed--;
    }
    gaps.list(group, occurrence);
    listed++;
  }

  /**
   * Lists a hint if there is room. Hints change neither the counts nor the result.
   *
   * @param hint the hint
   */
  public void hint(Finding hint) {
    Finding.Occurrence occurrence = hint.occurrence();
    Group group = hints.count(hint, 1);
    if (group == null) {
      return;
    }
    if (listed == MAX_OCCURRENCES) {
      hints.markTruncated();
      return;
    }
    hints.list(group, occurrence);
    listed++;
  }

  /**
   * The counts so far.
   *
   * @return the counts
   */
  public Counts counts() {
    return new Counts(met + notAssessable + gaps.count(), met, notAssessable);
  }

  /**
   * Writes the evidence file into the output directory of the run.
   *
   * @param context the input of the check
   * @return the reference for the result of the check
   * @throws IOException if the file cannot be written; the check lets it pass, so that the engine
   *     records {@code CHECK_FAILED}
   */
  public EvidenceFile write(CheckContext context) throws IOException {
    StringWriter empty = new StringWriter();
    document(new JsonOut(empty), context, List.of(), List.of());
    long room = MAX_BYTES - RESERVE - bytes(empty);
    List<Listed> shownGaps = new ArrayList<>();
    List<Listed> shownHints = new ArrayList<>();
    room = fitGroups(gaps, shownGaps, room);
    room = fitGroups(hints, shownHints, room);
    room = fitOccurrences(shownGaps, room);
    fitOccurrences(shownHints, room);

    Path file = context.outputDirectory().resolve(FILE_NAME);
    try (Writer out = Files.newBufferedWriter(file, UTF_8)) {
      document(new JsonOut(out), context, shownGaps, shownHints);
    } catch (IOException e) {
      Files.deleteIfExists(file);
      throw e;
    }
    return new EvidenceFile(
        FILE_NAME, "application/json", EvidenceRole.LOG, "Counts, remaining gaps and hints");
  }

  /** A group in the document with the number of its occurrences that are listed. */
  private static final class Listed {
    private final Group group;
    private int occurrences;

    Listed(Group group) {
      this.group = group;
    }
  }

  /** Takes the first groups that fit, without their occurrences; returns the room left. */
  private static long fitGroups(FindingGroups findings, List<Listed> shown, long room)
      throws IOException {
    for (Group group : findings.groups()) {
      StringWriter text = new StringWriter();
      group.write(new JsonOut(text, 2), 0);
      // a comma, and the line that closes a list with occurrences
      long size = bytes(text) + 16;
      if (size > room) {
        return 0;
      }
      room -= size;
      shown.add(new Listed(group));
    }
    return room;
  }

  /** Takes the first occurrences that fit; returns the room left. */
  private static long fitOccurrences(List<Listed> shown, long room) throws IOException {
    for (Listed listed : shown) {
      for (Finding.Occurrence occurrence : listed.group.occurrences()) {
        StringWriter text = new StringWriter();
        occurrence.write(new JsonOut(text, 4));
        long size = bytes(text) + 1;
        if (size > room) {
          return 0;
        }
        room -= size;
        listed.occurrences++;
      }
    }
    return room;
  }

  private static long bytes(StringWriter text) {
    return text.toString().getBytes(UTF_8).length;
  }

  private void document(
      JsonOut out, CheckContext context, List<Listed> shownGaps, List<Listed> shownHints)
      throws IOException {
    Counts counts = counts();
    out.beginObject();
    out.name("definition").beginObject().member("id", context.definitionRef().id());
    out.name("digest").beginObject();
    out.member("algorithm", context.definitionRef().digest().algorithm());
    out.member("value", context.definitionRef().digest().value()).endObject().endObject();
    out.name("parameters").value(context.parameters());
    out.name("counts").beginObject().member("total", counts.total());
    out.member("met", counts.met()).member("notAssessable", counts.notAssessable()).endObject();
    groups(out, "gaps", gaps, shownGaps);
    groups(out, "hints", hints, shownHints);
    out.member("truncated", truncated(gaps, shownGaps) || truncated(hints, shownHints));
    out.endObject().finish();
  }

  private static void groups(JsonOut out, String name, FindingGroups findings, List<Listed> shown)
      throws IOException {
    out.name(name).beginArray();
    for (Listed listed : shown) {
      listed.group.write(out, listed.occurrences);
    }
    out.endArray();
    out.member(name + "Omitted", findings.omitted() + findings.groups().size() - shown.size());
  }

  private static boolean truncated(FindingGroups findings, List<Listed> shown) {
    return findings.truncated()
        || shown.size() < findings.groups().size()
        || shown.stream().anyMatch(l -> l.occurrences < l.group.occurrences().size());
  }
}
