package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.Optional;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/**
 * A code in use.
 *
 * @param code the code as in the data, without spaces around it; of more than 1,000 characters only
 *     the beginning and the end
 * @param objects the number of objects that have it
 * @param first the address of the first one
 * @param target the code of the model it stands for, empty if there is none
 */
public record CodeCount(String code, long objects, Part.Address first, Optional<String> target) {}
