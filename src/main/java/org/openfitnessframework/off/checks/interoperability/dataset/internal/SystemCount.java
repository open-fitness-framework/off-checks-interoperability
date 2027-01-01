package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.OptionalInt;

/**
 * A coordinate reference system in use.
 *
 * @param epsg its code in the EPSG register; empty for all that is not recognised or not stated
 * @param objects the number of objects with a geometry in it
 */
public record SystemCount(OptionalInt epsg, long objects) {}
