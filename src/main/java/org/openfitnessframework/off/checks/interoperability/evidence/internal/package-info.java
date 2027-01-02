/**
 * The evidence every check of this plug-in writes: counts first, then the gaps with their places,
 * then the hints, within fixed limits. {@link
 * org.openfitnessframework.off.checks.interoperability.evidence.internal.EvidenceWriter} is the
 * only way to write evidence. A check reports kinds from its fixed list and passes only names,
 * numbers, addresses, places in a description and points of a pinned public list ({@link
 * org.openfitnessframework.off.checks.interoperability.evidence.internal.ListedPoint}). The only
 * value from the data that it can pass is a code, as a {@link
 * org.openfitnessframework.off.checks.interoperability.evidence.internal.ShownCode}.
 */
@NullMarked
package org.openfitnessframework.off.checks.interoperability.evidence.internal;

import org.jspecify.annotations.NullMarked;
