package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/**
 * The two ends of a line in ETRS89. They are equal if the line has a single position or is closed.
 *
 * @param first its first position
 * @param last its last position
 */
public record Ends(Position first, Position last) {}
