package org.openfitnessframework.off.checks.interoperability.description.internal;

/**
 * What reading the descriptions of a snapshot gives: the datasets, or the errors, never both.
 *
 * <pre>{@code
 * switch (DescriptionReader.read(context)) {
 *   case InvalidDescription invalid -> { return invalid.result(context, limits); }
 *   case ValidDescription valid -> { ... valid.datasets() ... }
 * }
 * }</pre>
 */
public sealed interface DescriptionResult permits ValidDescription, InvalidDescription {}
