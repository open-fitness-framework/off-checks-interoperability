package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.function.IntFunction;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Data exactly at a limit is read; one more stops with the limit in the message. */
class LimitsTest {

  @TempDir Path dir;

  private void describe(String more) {
    Data.description(dir, Data.type("a.data", "t:T", more));
  }

  private static String many(int count, IntFunction<String> part) {
    return IntStream.range(0, count).mapToObj(part).collect(joining());
  }

  private void isRead(String... objects) {
    Data.gml(dir.resolve("a.data"), objects);
    assertThat(Data.errors(dir)).isEmpty();
  }

  private void isTooMuch(String code, String limit, String... objects) {
    Data.gml(dir.resolve("a.data"), objects);
    isTooMuch(code, limit);
  }

  private void isTooMuch(String code, String limit) {
    assertThat(Data.errors(dir))
        .singleElement()
        .satisfies(e -> {
          assertThat(e.code()).isEqualTo(code);
          assertThat(e.message()).contains(limit);
          assertThat(e.file()).isEqualTo("a.data");
        });
    assertThat(((InvalidData) Data.read(dir)).limitation()).isEqualTo("DATASET_UNREADABLE");
  }

  private static String deep(int levels) {
    return "<t:T>" + "<t:e>".repeat(levels - 3) + "</t:e>".repeat(levels - 3) + "</t:T>";
  }

  @Test
  void levelsAttributesAndNames() {
    describe("");
    isRead(deep(100));
    isTooMuch("LIMIT_EXCEEDED", "100 levels", deep(101));
    isRead("<t:T" + many(100, i -> " a" + i + "=''") + "/>");
    isTooMuch("LIMIT_EXCEEDED", "100 attributes", "<t:T" + many(101, i -> " a" + i + "=''") + "/>");
    String name = "n".repeat(1000);
    isRead("<t:T><t:" + name + " " + name + "=''/></t:T>");
    isTooMuch("LIMIT_EXCEEDED", "1,000 characters", "<t:T><t:n" + name + "/></t:T>");
  }

  @Test
  void textsAndAllTextsOfAnObject() {
    String full = "x".repeat(1 << 24);
    describe("");
    isRead("<t:T><t:a>" + full + "</t:a></t:T>");
    isTooMuch("LIMIT_EXCEEDED", "16 MiB", "<t:T><t:a>x" + full + "</t:a></t:T>");
    describe(
        ", \"additions\": { \"t:a\": { \"type\": \"string\", \"x-ogc-role\": \"id\" },"
            + " \"t:b\": { \"type\": \"string\", \"enum\": [] } }");
    isRead("<t:T><t:a>" + full + "</t:a></t:T>");
    isTooMuch("LIMIT_EXCEEDED", "16 MiB", "<t:T><t:a>" + full + "</t:a><t:b>x</t:b></t:T>");
  }

  @Test
  void elementsOfAnObjectType() {
    describe("");
    String thousand = many(1000, i -> "<t:e" + i + "/>");
    isRead("<t:T>" + thousand + "</t:T>", "<t:T><t:e0/></t:T>");
    isTooMuch(
        "LIMIT_EXCEEDED", "1,000 elements", "<t:T>" + thousand + "</t:T>", "<t:T><t:x/></t:T>");
    isRead("<t:T><t:x>" + thousand + "</t:x></t:T>");
    isTooMuch(
        "LIMIT_EXCEEDED", "1,000 different nested", "<t:T><t:x>" + thousand + "<t:y/></t:x></t:T>");
    isRead(many(1000, i -> "<t:U" + i + "/>").replace("/>", "/></c:member><c:member>") + "<t:T/>");
    isTooMuch(
        "LIMIT_EXCEEDED",
        "1,000 object types",
        many(1001, i -> "<t:U" + i + "/>").replace("/>", "/></c:member><c:member>") + "<t:T/>");
  }

  @Test
  void codesOfAnElement() {
    describe(", \"additions\": { \"t:c\": { \"type\": \"string\", \"enum\": [] } }");
    String codes = many(10_000, i -> "<t:c>" + i + "</t:c>");
    isRead("<t:T>" + codes + "</t:T>", "<t:T><t:c>7</t:c></t:T>");
    isTooMuch("LIMIT_EXCEEDED", "10,000 different codes", "<t:T>" + codes + "<t:c>x</t:c></t:T>");
  }

  @Test
  void longCodesAreToldApart() {
    String code = "x".repeat(2000);
    describe(", \"additions\": { \"t:c\": { \"type\": \"string\", \"enum\": [] } }");
    isRead("<t:T><t:c>" + code + "a</t:c><t:c>" + code + "b</t:c></t:T>");
    assertThat(Data.view(dir).objectTypes().getFirst().values().getFirst().codes())
        .hasSize(2)
        .allMatch(c -> c.code().length() <= 1001);
  }

  @Test
  void linksOfAnObjectType() {
    Data.model(dir, "\"c\": { \"type\": \"string\", \"enum\": [] }");
    describe(
        ", \"model\": \"m.json\", \"properties\": { \"c\": { \"from\": \"t:c\", \"linked\":"
            + " { \"file\": \"a.data\", \"source\": \"t:T\", \"via\": \"t:of\" } } }");
    String links = many(Links.MAX, i -> "<t:of xlink:href='#i" + i + "'/>");
    isTooMuch("LIMIT_EXCEEDED", "1,000,000", "<t:T>" + links + "<t:of xlink:href='#x'/></t:T>");
  }

  @Test
  void objectsOfAllDescribedTypesTogether() {
    Path file = dir.resolve("a.data");
    Data.description(dir, Data.type("a.data", "T", "") + "," + Data.type("a.data", "U", ""));
    String rows = "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n LIMIT %d)";
    Data.geoPackage(
        file,
        "CREATE TABLE T (a)",
        "CREATE TABLE U (a)",
        "CREATE TABLE other (a)",
        Data.listed("T"),
        Data.listed("U"),
        Data.listed("other"),
        rows.formatted(60_000) + " INSERT INTO T SELECT i FROM n",
        rows.formatted(40_000) + " INSERT INTO U SELECT i FROM n",
        rows.formatted(100_001) + " INSERT INTO other SELECT i FROM n");
    assertThat(Data.view(dir).objectTypes())
        .extracting(ObjectTypeView::objects)
        .containsExactly(60_000L, 40_000L);
    Data.change(file, "INSERT INTO U VALUES (1)");
    isTooMuch("TOO_MANY_OBJECTS", "100,000");
  }

  @Test
  void aGeoPackageHasTheSameLimits() {
    Path file = dir.resolve("a.data");
    Data.description(
        dir,
        Data.type(
            "a.data", "T", ", \"additions\": { \"a\": { \"type\": \"string\", \"enum\": [] } }"));
    Data.geoPackage(
        file,
        "CREATE TABLE T (a TEXT, b TEXT" + many(998, i -> ", c" + i) + ")",
        Data.listed("T"),
        "INSERT INTO T (a) VALUES (printf('%.*c', 16777216, 'x'))",
        "INSERT INTO T (b) VALUES (printf('%.*c', 16777216, 'x'))");
    assertThat(Data.view(dir).objectTypes().getFirst().elements()).hasSize(1000);
    Data.change(file, "INSERT INTO T (a) VALUES (printf('%.*c', 16777217, 'x'))");
    isTooMuch("LIMIT_EXCEEDED", "16 MiB");
    Data.change(file, "DELETE FROM T", "INSERT INTO T (b) VALUES (printf('%.*c', 16777217, 'x'))");
    isTooMuch("LIMIT_EXCEEDED", "16 MiB");
    Data.change(
        file,
        "DELETE FROM T",
        "WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n LIMIT 10001)"
            + " INSERT INTO T (a) SELECT i FROM n");
    isTooMuch("LIMIT_EXCEEDED", "10,000 different codes");
    Data.change(file, "DELETE FROM T", "ALTER TABLE T ADD COLUMN more");
    isTooMuch("LIMIT_EXCEEDED", "1,000 elements");
  }
}
