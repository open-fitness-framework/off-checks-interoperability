package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * Findings grouped by code and message, in the order in which they were first found. Only the first
 * groups and occurrences are kept; everything else is counted.
 */
final class FindingGroups {

  /** Findings of one kind with the same message. */
  static final class Group {
    private final String code;
    private final String message;
    private final List<Finding.Occurrence> occurrences = new ArrayList<>();
    private long count;

    private Group(String code, String message) {
      this.code = code;
      this.message = message;
    }

    List<Finding.Occurrence> occurrences() {
      return occurrences;
    }

    /** Writes the group with only its first occurrences. */
    void write(JsonOut out, int listed) throws IOException {
      out.beginObject().member("code", code).member("message", message).member("count", count);
      out.name("occurrences").beginArray();
      for (Finding.Occurrence occurrence : occurrences.subList(0, listed)) {
        occurrence.write(out);
      }
      out.endArray().endObject();
    }
  }

  private final EvidenceLimits limits;
  private final Map<String, Group> groups = new LinkedHashMap<>();
  private final DistinctKeys omitted = new DistinctKeys();
  private final Deque<Group> listing = new ArrayDeque<>();
  private long count;
  private boolean truncated;

  FindingGroups(EvidenceLimits limits) {
    this.limits = limits;
  }

  /**
   * Counts a finding.
   *
   * @param number how many have it
   * @return its group if the occurrence may still be listed, else {@code null}
   */
  @Nullable Group count(Finding finding, long number) {
    String code = finding.code();
    String message = finding.message();
    String key = code + '\0' + message;
    Group group = groups.get(key);
    if (group == null) {
      if (groups.size() == limits.maxGroups()) {
        count += number;
        omitted.add(key);
        truncated = true;
        return null;
      }
      group = new Group(code, message);
      groups.put(key, group);
    }
    count += number;
    group.count += number;
    if (group.occurrences.size() == limits.maxOccurrencesPerGroup()) {
      truncated = true;
      return null;
    }
    return group;
  }

  void list(Group group, Finding.Occurrence occurrence) {
    group.occurrences.add(occurrence);
    listing.addLast(group);
  }

  /** Gives up the occurrence listed last; {@code false} if none is listed. */
  boolean unlistLast() {
    Group last = listing.pollLast();
    if (last == null) {
      return false;
    }
    last.occurrences.removeLast();
    truncated = true;
    return true;
  }

  void markTruncated() {
    truncated = true;
  }

  Collection<Group> groups() {
    return groups.values();
  }

  /** What all findings count as, listed or not. */
  long count() {
    return count;
  }

  /** The number of groups that are not kept. */
  long omitted() {
    return omitted.size();
  }

  boolean truncated() {
    return truncated;
  }
}
