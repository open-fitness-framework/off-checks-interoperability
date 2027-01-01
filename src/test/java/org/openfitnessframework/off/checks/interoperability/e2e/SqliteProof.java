package org.openfitnessframework.off.checks.interoperability.e2e;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.json.JsonValue;

/**
 * What the sample check found out about the SQLite library, from the details of its first record
 * (PROJ-3 AC-22, AC-23). Asked for on the command line and in the check runner.
 */
final class SqliteProof {

  private SqliteProof() {}

  private static String detail(VerifiedReport report, String name) {
    JsonValue details =
        Objects.requireNonNull(
            report.credential().offReport().assertions().get(0).details(), "details");
    return Reports.text(details, name);
  }

  /**
   * Writing, attaching a database and loading an extension were refused.
   *
   * @param report the verified report
   */
  static void assertReadOnly(VerifiedReport report) {
    for (String attempt : new String[] {"write", "attach", "extension"}) {
      assertThat(detail(report, attempt)).as(attempt).isEqualTo("refused");
    }
  }

  /**
   * The classes came from the engine, in the version this project is compiled against.
   *
   * @param report the verified report
   */
  static void assertLibraryOfTheEngine(VerifiedReport report) {
    String expected = Ofe.property("sqlite-jdbc.version");
    String actual = detail(report, "sqliteJdbcVersion");
    assertThat(detail(report, "sqliteFrom")).isEqualTo("engine");
    assertThat(actual)
        .as(
            "sqlite-jdbc of the engine is %s, sqlite-jdbc.version in pom.xml is %s: see"
                + " \"SQLite library of the engine\" in docs/stack.md",
            actual, expected)
        .isEqualTo(expected);
    assertThat(expected).startsWith(detail(report, "sqliteVersion"));
  }
}
