package org.openfitnessframework.off.checks.interoperability.plugin;

import java.util.Set;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.Digest;

/**
 * The definition {@code ArtifactRef}s of this plug-in, pinned (PROJ-3 AC-13). A feature that adds a
 * definition adds its reference here, in the same pull request as the check and the manifest entry.
 * A definition document never changes once released: other bytes are a new definition version with
 * a new id.
 */
public final class PinnedDefinitions {

  private PinnedDefinitions() {}

  /** The pinned definitions of the main JAR. */
  public static final Set<ArtifactRef> MAIN =
      Set.of(
          pin(
              "code-documentation/0.1",
              "317c92d5ee530e2a8c7ba6cd2597bda8f159286be14f185d5341d50463d4a350"),
          pin(
              "combined-identifier-uniqueness/0.1",
              "533eb6a635bf79fa3c6748409f1c410deb2aa8748d10f2c7ab28b7858dc5d763"),
          pin(
              "common-reference-system/0.1",
              "71bfb9bb230f1bd70bff59da37fe2b257dbbb2844c0c5d15edc8cd3c561a97ae"),
          pin(
              "comparable-crossing-classes/0.1",
              "f1e4314d4e3d110b5496db9601c506d8172978ae9c0a69b7b1e6a14751e1777c"),
          pin(
              "connected-crossings/0.1",
              "8346f0efb603a6b65d6c233aa6272f615deb60a652719a8b0c3e461011ccb4bf"),
          pin(
              "element-documentation/0.1",
              "f8ab79c770497e9d6296cf25bc4645c874f4b02ccfa0b573c7efc1656ddb6f94"),
          pin(
              "identifier-completeness/0.1",
              "20a5ef6d19cf91735e573f1cd9805df19c304b62e5f598be834e4fc0a89c5c70"),
          pin(
              "identifier-uniqueness/0.1",
              "6ade10d6731627a68a572a57662873675bee0a71e2c85726d14611707c2d4e80"),
          pin(
              "key-element-documentation/0.1",
              "fd2a12570d112315798f6d4ce7eed1b371e9787fb731959a1a8998aa8f14e4de"),
          pin(
              "mandatory-element-completeness/0.1",
              "07d99e8ffcc2b6d600ca41a8509b2981ab4e05446ad8fe8932bd7554d9d30404"),
          pin(
              "spatial-reference-consistency/0.1",
              "5b0fdad4918105f047404e9f1f2e2c5d9f96257863c5d55bfa668e425a4f7a05"));

  /**
   * A pinned definition.
   *
   * @param name its name without version
   * @return the reference
   */
  public static ArtifactRef named(String name) {
    return MAIN.stream()
        .filter(r -> r.id().startsWith("https://open-fitness-framework.org/defs/" + name + "/"))
        .findFirst()
        .orElseThrow();
  }

  private static ArtifactRef pin(String name, String sha256) {
    return new ArtifactRef(
        "https://open-fitness-framework.org/defs/" + name, new Digest("sha-256", sha256));
  }
}
