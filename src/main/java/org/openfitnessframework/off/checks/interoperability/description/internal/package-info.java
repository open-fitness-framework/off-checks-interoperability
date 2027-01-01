/**
 * The dataset description (PROJ-4): {@code dataset-description.json} next to the data, and the
 * model files in OGC Schemas 1.0 that it names. {@link
 * org.openfitnessframework.off.checks.interoperability.description.internal.DescriptionReader} is
 * the only way for a check to read them. It returns either one checked view of every dataset or the
 * errors with their places. What is only not filled in is empty in the view. Nothing named by an
 * address is ever opened.
 *
 * @see <a href="https://docs.ogc.org/is/23-058r2/23-058r2.html">OGC API – Features – Part 5 /
 *     Common – Part 3: Schemas 1.0</a>
 */
@NullMarked
package org.openfitnessframework.off.checks.interoperability.description.internal;

import org.jspecify.annotations.NullMarked;
