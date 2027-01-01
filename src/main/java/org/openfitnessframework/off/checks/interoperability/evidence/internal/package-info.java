/**
 * The evidence every check of this plug-in writes: counts first, then the gaps with their places,
 * then the hints, within fixed limits. {@link
 * org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter} is the
 * only way to write evidence. It has no parameter for a value from the data: a check reports kinds
 * from its fixed list and passes only names, numbers, addresses and places in a description.
 */
@NullMarked
package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import org.jspecify.annotations.NullMarked;
