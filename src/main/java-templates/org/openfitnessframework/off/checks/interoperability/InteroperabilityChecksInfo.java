package org.openfitnessframework.off.checks.interoperability;

/** Static facts about this build of the interoperability checks. */
public final class InteroperabilityChecksInfo {

  /** The version of the OFF specification these checks implement. */
  public static final String SPEC_VERSION = "0.3-draft";

  /**
   * The version of this plug-in and of each of its checks: the Maven project version, filled in by
   * the build. It is written nowhere but in {@code pom.xml}.
   */
  public static final String VERSION = "${project.version}";

  private InteroperabilityChecksInfo() {}
}
