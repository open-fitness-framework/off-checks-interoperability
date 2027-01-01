package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static java.nio.charset.StandardCharsets.US_ASCII;
import static java.nio.charset.StandardCharsets.UTF_16BE;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.xml.stream.XMLStreamReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Encodings, positions and sizes in an XML file. Adapted from EncodingTest and LimitsTest of
 * off-checks-inspire-tn.
 */
class XmlStreamTest {

  private static final String DOC = "<a><b/></a>";
  private static final Charset UTF_32BE = Charset.forName("UTF-32BE");
  private static final Charset UTF_32LE = Charset.forName("UTF-32LE");
  private static final int VALUE = Limit.VALUE_LENGTH.value();

  @TempDir Path dir;

  /** The elements with their positions, and at the end the error with its position. */
  private List<String> read(byte[] bytes) {
    Path file = dir.resolve("a.xml");
    Data.write(file, bytes);
    return read(file);
  }

  private static List<String> read(Path file) {
    List<String> found = new ArrayList<>();
    try {
      XmlStream.read(
          file,
          new XmlStream.Events() {
            @Override
            public void start(XMLStreamReader reader, int line, int column) {
              found.add(reader.getLocalName() + "@" + line + ":" + column);
            }

            @Override
            public void end() {}

            @Override
            public void text(XMLStreamReader reader) {}
          });
    } catch (StopReading e) {
      found.add(e.rule() + "@" + e.line() + ":" + e.column());
    } catch (InterruptedException e) {
      throw new AssertionError(e);
    }
    return found;
  }

  private List<String> read(String text) {
    return read(text.getBytes(UTF_8));
  }

  private static byte[] marked(int[] mark, String text, Charset charset) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (int b : mark) {
      out.write(b);
    }
    out.writeBytes(text.getBytes(charset));
    return out.toByteArray();
  }

  private static String declared(String encoding) {
    return "<?xml version='1.0' encoding='" + encoding + "'?>" + DOC;
  }

  @Test
  void encodingsAreFoundFromMarkAndDeclaration() {
    int[] none = {};
    int[] utf8 = {0xEF, 0xBB, 0xBF};
    int[] little = {0xFF, 0xFE};
    int[] little32 = {0xFF, 0xFE, 0, 0};
    int[] big32 = {0, 0, 0xFE, 0xFF};
    for (byte[] bytes :
        List.of(
            marked(utf8, DOC, UTF_8),
            marked(utf8, declared("UTF-8"), UTF_8),
            marked(none, declared("UTF-16"), UTF_16LE),
            marked(none, declared("UTF-16"), UTF_16BE),
            marked(little, declared("UTF-16LE"), UTF_16LE),
            marked(new int[] {0xFE, 0xFF}, DOC, UTF_16BE),
            marked(big32, DOC, UTF_32BE),
            marked(little32, declared("UTF-32"), UTF_32LE),
            marked(none, DOC, UTF_32BE),
            marked(none, declared("UTF-32"), UTF_32LE),
            marked(none, "<?xml version=\"1.0\"?>" + DOC, UTF_8),
            marked(none, "<?xml version='1.0' encoding = \"us-ascii\" ?>" + DOC, UTF_8),
            marked(none, "<?xml-stylesheet href='x'?>" + DOC, UTF_8))) {
      assertThat(read(bytes)).hasSize(2).last().asString().startsWith("b@1:");
    }
    for (byte[] bytes :
        List.of(
            marked(little, declared("UTF-8"), UTF_16LE),
            marked(little, declared("UTF-16BE"), UTF_16LE),
            marked(utf8, declared("ISO-8859-1"), UTF_8),
            marked(none, declared("UTF-16"), US_ASCII),
            marked(none, declared("UTF-8"), UTF_16BE),
            marked(big32, declared("UTF-16"), UTF_32BE),
            marked(none, declared("not a charset!"), UTF_8),
            marked(none, declared(""), UTF_8),
            marked(new int[] {0xFF, 0x3C}, DOC, UTF_8))) {
      assertThat(read(bytes)).containsExactly("ENCODING@1:1");
    }
  }

  @Test
  void aCharacterThatIsCutOffIsAnErrorOfTheEncoding() {
    byte[] bytes = marked(new int[] {}, DOC + "<!--?", UTF_8);
    bytes[bytes.length - 1] = (byte) 0xC3;
    assertThat(read(bytes)).last().asString().startsWith("ENCODING@1:");
  }

  @Test
  void positionsCountCharactersAndLines() {
    assertThat(read("<a>\r\n<!-- \ud83d\ude00 -->\r\ud83d\ude00<b/>\n<c/></a>"))
        .containsExactly("a@1:1", "b@3:2", "c@4:1");
  }

  @Test
  void markupInCommentsAndValuesIsNoTag() {
    assertThat(
            read(
                "<?xml version='1.0'?><?pi a?b ?>\n<a t='x>y' u=\"--\"><!-- <b> - -->"
                    + "<![CDATA[ <c/> ]] ]]><d ><e /></d >&lt;&amp;&#60;</a >"))
        .containsExactly("a@2:1", "d@2:54", "e@2:58");
  }

  @Test
  void brokenTagsAreErrors() {
    for (String content :
        List.of(
            "<b x y='1' z/>",
            "<b x=y/>",
            "<b x='1'/ >",
            "<b x/>",
            "<b x>",
            "<!ELEMENT x><b/>",
            "<!x>",
            "&" + "x".repeat(40),
            "&x;")) {
      assertThat(read("<a>" + content + "</a>"))
          .as(content)
          .last()
          .asString()
          .startsWith("NOT_WELL_FORMED@");
    }
    assertThat(read("<a><!DOCTYPE x></a>")).last().asString().contains("@");
  }

  @Test
  void sizesAreCheckedBeforeTheParserKeepsThem() {
    String full = "x".repeat(VALUE);
    for (String content :
        List.of(
            "<b>&amp;&#x1F600;\r\n" + full.substring(3) + "</b>",
            "<b v='" + full + "'/>",
            "<!--" + full + "-->",
            "<![CDATA[" + full + "]]>")) {
      assertThat(read("<a>" + content + "</a>").getLast()).doesNotContain("LIMIT");
    }
    for (String content :
        List.of(
            "<b>" + full + "x</b>",
            "<b v='" + full + "x'/>",
            "<!--" + full + "x-->",
            "<![CDATA[" + full + "x]]>",
            "<?pi " + full + "?>")) {
      assertThat(read("<a>" + content + "</a>").getLast()).startsWith("LIMIT_TEXT@1:");
    }
    assertThat(read("<a><p" + "n".repeat(1000) + ":b/></a>").getLast()).isEqualTo("LIMIT_NAME@1:4");
  }

  @Test
  void aFileThatIsGoneIsUnreadable() {
    assertThat(read(dir.resolve("gone.xml"))).containsExactly("UNREADABLE@0:0");
  }
}
