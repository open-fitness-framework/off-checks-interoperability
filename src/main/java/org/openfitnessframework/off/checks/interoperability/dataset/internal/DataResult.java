package org.openfitnessframework.off.checks.interoperability.dataset.internal;

/**
 * What reading the datasets of a snapshot gives: the views of all of them, or the errors, never
 * both.
 *
 * <pre>{@code
 * switch (DataReader.read(context)) {
 *   case InvalidData invalid -> { return invalid.result(context, limits); }
 *   case ValidData valid -> { ... valid.datasets() ... }
 * }
 * }</pre>
 */
public sealed interface DataResult permits ValidData, InvalidData {}
