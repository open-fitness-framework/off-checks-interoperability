package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.List;

/**
 * The views of all datasets of a snapshot.
 *
 * @param datasets the datasets, at least one, in the order of their paths
 */
public record ValidData(List<DatasetView> datasets) implements DataResult {
  /** Copies the list. */
  public ValidData {
    datasets = List.copyOf(datasets);
  }
}
