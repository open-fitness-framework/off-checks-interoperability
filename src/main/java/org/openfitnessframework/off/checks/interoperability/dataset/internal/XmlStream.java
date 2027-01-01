package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.nio.channels.ClosedByInterruptException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.xml.XMLConstants;
import javax.xml.stream.Location;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import org.jspecify.annotations.Nullable;

/**
 * Streams the events of an XML file with the parser of the JDK, without document type declarations,
 * entities and anything external, within the fixed {@link Limit}s.
 */
final class XmlStream {

  /** Receives the events of one file. */
  interface Events {
    /** An element starts at a position; the reader is on it. */
    void start(XMLStreamReader reader, int line, int column) throws StopReading;

    /** An element ends. */
    void end() throws StopReading;

    /** A text, or a part of one; the reader is on it. */
    void text(XMLStreamReader reader) throws StopReading;
  }

  private XmlStream() {}

  static XMLInputFactory factory() {
    XMLInputFactory factory = XMLInputFactory.newDefaultFactory();
    factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
    factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
    factory.setProperty(XMLInputFactory.IS_NAMESPACE_AWARE, true);
    factory.setProperty(XMLInputFactory.IS_COALESCING, false);
    factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
    factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    // the guarded stream enforces our limits; those of the JDK must not differ
    factory.setProperty("jdk.xml.maxXMLNameLimit", "0");
    factory.setProperty("jdk.xml.elementAttributeLimit", "0");
    factory.setProperty("jdk.xml.maxElementDepth", "0");
    factory.setXMLResolver((publicId, systemId, baseUri, namespace) -> {
      throw new XMLStreamException("external access refused");
    });
    return factory;
  }

  /**
   * Reads a file to its end.
   *
   * @throws StopReading if it cannot be read or a limit is exceeded
   * @throws InterruptedException if the thread was interrupted
   */
  static void read(Path file, Events events) throws StopReading, InterruptedException {
    try (InputStream raw = Files.newInputStream(file);
        InputStream in = new BufferedInputStream(raw, 1 << 16)) {
      read(in, events);
    } catch (StopReading e) {
      throw e;
    } catch (IOException e) {
      if (isInterruption(e) || Thread.currentThread().isInterrupted()) {
        throw interrupted();
      }
      throw new StopReading(DataRule.UNREADABLE, 0, 0);
    }
  }

  private static void read(InputStream in, Events events) throws IOException, InterruptedException {
    byte[] head = new byte[EncodingDetector.HEAD];
    in.mark(head.length);
    int length = in.readNBytes(head, 0, head.length);
    in.reset();
    EncodingDetector.Detected detected = EncodingDetector.detect(head, length);
    if (detected == null) {
      throw new StopReading(DataRule.ENCODING, 1, 1);
    }
    in.skipNBytes(detected.bomLength());
    GuardedReader guard = new GuardedReader(in, detected.charset());
    XMLStreamReader reader = null;
    try {
      reader = factory().createXMLStreamReader(guard);
      walk(reader, guard, events);
    } catch (XMLStreamException e) {
      IOException cause = cause(e);
      if (cause != null) {
        throw cause;
      }
      Location at = e.getLocation();
      boolean isKnown = at != null && at.getLineNumber() > 0;
      throw new StopReading(
          DataRule.NOT_WELL_FORMED,
          isKnown ? at.getLineNumber() : 0,
          isKnown ? Math.max(1, at.getColumnNumber()) : 0);
    } finally {
      close(reader);
    }
  }

  private static void close(@Nullable XMLStreamReader reader) {
    try {
      if (reader != null) {
        reader.close();
      }
    } catch (XMLStreamException e) {
      // the file is closed by its own stream
    }
  }

  private static void walk(XMLStreamReader reader, GuardedReader guard, Events events)
      throws XMLStreamException, StopReading, InterruptedException {
    while (true) {
      int event = next(reader);
      if (Thread.currentThread().isInterrupted()) {
        throw interrupted();
      }
      switch (event) {
        case XMLStreamConstants.START_ELEMENT -> {
          guard.takeStartTag();
          events.start(reader, guard.tagLine, guard.tagColumn);
        }
        case XMLStreamConstants.END_ELEMENT -> events.end();
        case XMLStreamConstants.CHARACTERS, XMLStreamConstants.CDATA, XMLStreamConstants.SPACE ->
            events.text(reader);
        case XMLStreamConstants.ENTITY_REFERENCE ->
            throw new XMLStreamException("an entity without declaration", reader.getLocation());
        case XMLStreamConstants.END_DOCUMENT -> {
          return;
        }
        default -> {
          // comments and processing instructions
        }
      }
    }
  }

  private static int next(XMLStreamReader reader) throws XMLStreamException {
    try {
      return reader.hasNext() ? reader.next() : XMLStreamConstants.END_DOCUMENT;
    } catch (RuntimeException e) {
      // a failure of the parser itself on malformed input; its message is never used
      throw new XMLStreamException("parser failure", (Location) null, e);
    }
  }

  /** What the guarded stream has thrown through the parser. */
  private static @Nullable IOException cause(XMLStreamException e) {
    Throwable t = e;
    for (int i = 0; i < 16 && t != null; i++) {
      if (t instanceof StopReading stop) {
        return stop;
      }
      if (t instanceof IOException io && isInterruption(io)) {
        return io;
      }
      t =
          t instanceof XMLStreamException x && x.getNestedException() != null
              ? x.getNestedException()
              : t.getCause();
    }
    return null;
  }

  private static boolean isInterruption(IOException e) {
    return e instanceof ClosedByInterruptException || e instanceof InterruptedIOException;
  }

  private static InterruptedException interrupted() {
    Thread.interrupted();
    return new InterruptedException("reading was interrupted");
  }
}
