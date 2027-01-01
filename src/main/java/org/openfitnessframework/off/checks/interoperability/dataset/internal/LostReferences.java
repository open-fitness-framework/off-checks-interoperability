package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/**
 * References of linked objects that name no object of the type they should belong to.
 *
 * @param holder the name of the object type that has the references
 * @param number how many there are; several of an object to the same one count once
 * @param first the address of the first object that has one
 */
public record LostReferences(String holder, long number, Part.Address first) {}
