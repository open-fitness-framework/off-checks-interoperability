/**
 * OFF checks for the interoperability of spatial data: a check plug-in for the OFF Engine (OFE).
 *
 * <p>The checks measure identifiers, spatial reference and documentation of vector datasets in any
 * data model, and whether two road networks connect at agreed border crossings. They compare the
 * data with the dataset description that comes with it. They produce evidence only. They never read
 * thresholds and never decide fitness.
 *
 * @see <a
 *     href="https://github.com/open-fitness-framework/off-specification/blob/main/spec/0.3/open-fitness-framework-spec.md">OFF
 *     0.3 draft</a>
 */
@NullMarked
package org.openfitnessframework.off.checks.interoperability;

import org.jspecify.annotations.NullMarked;
