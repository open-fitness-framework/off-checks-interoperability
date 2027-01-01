package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/**
 * An innermost part of a property of which the description names only other parts.
 *
 * @param path its path as in the data
 * @param objects the number of objects that have a value there, at least one
 */
public record UnnamedPart(String path, long objects) {}
