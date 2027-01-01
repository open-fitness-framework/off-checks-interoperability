/**
 * The one view of a dataset (PROJ-5), whatever its format: object types, elements, values, codes
 * and reference systems. {@link
 * org.openfitnessframework.off.checks.interoperability.dataset.internal.DataReader} is the only way
 * for a check to get data. It reads the descriptions first and returns either the views of all
 * datasets or the errors. Only this package knows formats: GeoPackage and GML 3.2. Nothing named by
 * an address is ever opened, and no error or hint holds a value from the data.
 */
@NullMarked
package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import org.jspecify.annotations.NullMarked;
