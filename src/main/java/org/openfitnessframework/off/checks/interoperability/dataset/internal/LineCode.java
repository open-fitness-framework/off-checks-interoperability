package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Optional;

/**
 * A code that a line has.
 *
 * @param code the code as in the data, without spaces around it
 * @param target what the description maps it to, in the form of the model that the description
 *     names; empty if it maps it to nothing. A check that measures against a pinned model must look
 *     it up there
 */
public record LineCode(String code, Optional<String> target) {}
