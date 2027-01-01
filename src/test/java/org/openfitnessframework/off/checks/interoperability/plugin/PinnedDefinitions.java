package org.openfitnessframework.off.checks.interoperability.plugin;

import java.util.Set;
import org.openfitnessframework.off.core.model.ArtifactRef;

/**
 * The definition {@code ArtifactRef}s of this plug-in, pinned (PROJ-3 AC-13). A feature that adds a
 * definition adds its reference here, in the same pull request as the check and the manifest entry.
 * A definition document never changes once released: other bytes are a new definition version with
 * a new id.
 */
public final class PinnedDefinitions {

  private PinnedDefinitions() {}

  /** The pinned definitions of the main JAR. */
  public static final Set<ArtifactRef> MAIN = Set.of();
}
