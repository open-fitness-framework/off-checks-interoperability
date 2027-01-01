package org.openfitnessframework.off.checks.interoperability.description.internal;

import java.util.List;

/**
 * The checked descriptions of a snapshot.
 *
 * @param datasets the datasets, at least one, in the order of their paths
 */
public record ValidDescription(List<Dataset> datasets) implements DescriptionResult {
  /** Copies the list. */
  public ValidDescription {
    datasets = List.copyOf(datasets);
  }
}
