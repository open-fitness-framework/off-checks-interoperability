package org.openfitnessframework.off.checks.interoperability.example;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Draws both networks with the border and the crossings as SVG (PROJ-9 AC-19). */
final class RoadMap {

  private static final int WIDTH = 1200;
  private static final int HEIGHT = 1000;
  private static final int TOP = 84;
  private static final double PIXELS_PER_METRE = 0.0096;
  private static final double WEST = -61_000;
  private static final double NORTH = 44_000;

  /** Points closer to each other than this, in pixels, are not worth a line. */
  private static final double FINEST = 0.8;

  private static final String AURIA = "#257de0";
  private static final String BOREA = "#f47230";
  private static final String INK = "#191919";
  private static final String MUTED = "#666666";
  private static final List<String> THICKNESS = List.of("5", "3.2", "1.8", "1");

  private final List<String> lines = new ArrayList<>();

  private RoadMap() {}

  /**
   * Draws the map.
   *
   * @param countries the networks
   * @return the file
   */
  static byte[] svg(Countries countries) {
    return new RoadMap().draw(countries).getBytes(UTF_8);
  }

  private String draw(Countries countries) {
    lines.add(
        """
        <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 %d %d" role="img" \
        aria-labelledby="title description" font-family="system-ui, sans-serif">
        <title id="title">The invented countries Auria and Borea</title>
        <desc id="description">Road networks of Auria in the north and Borea in the south, by road \
        class. They meet at ten numbered crossings on the border.</desc>
        <rect width="100%%" height="100%%" fill="#ffffff"/>\
        """
            .formatted(WIDTH, HEIGHT));
    text(24, 38, 24, INK, "start", "Auria and Borea: two road networks, ten crossings");
    text(
        24,
        62,
        14,
        MUTED,
        "start",
        "Invented countries in the open sea. Auria lies north of the border.");
    for (int rank = 4; rank > 0; rank--) {
      roads(countries.auria(), rank, AURIA);
      roads(countries.borea(), rank, BOREA);
    }
    List<Point> border = Border.LINE.stream().map(p -> Extract.SEA.point(p.x(), p.y())).toList();
    lines.add(
        "<path fill=\"none\" stroke=\""
            + INK
            + "\" stroke-width=\"1.6\" stroke-dasharray=\"8 4 2 4\" d=\""
            + path(border)
            + "\"/>");
    for (int number = 1; number <= Border.CROSSINGS.size(); number++) {
      Point place = Border.crossing(number);
      Point at = pixel(Extract.SEA.point(place.x(), place.y()));
      lines.add(
          String.format(
              Locale.ROOT,
              "<circle cx=\"%.1f\" cy=\"%.1f\" r=\"10\" fill=\"#ffffff\" stroke=\"%s\""
                  + " stroke-width=\"1.6\"/>",
              at.x(),
              at.y(),
              INK));
      text(at.x(), at.y() + 4, 12, INK, "middle", Integer.toString(number));
    }
    name(905, 300, "Auria");
    name(905, 760, "Borea");
    legend();
    lines.add("</svg>\n");
    return String.join("\n", lines);
  }

  private void roads(List<Link> links, int rank, String colour) {
    StringBuilder all = new StringBuilder();
    for (Link link : links) {
      if (link.rank() == rank) {
        all.append(path(link.line()));
      }
    }
    lines.add(
        "<path fill=\"none\" stroke-linejoin=\"round\" stroke-linecap=\"round\" stroke=\""
            + colour
            + "\" stroke-width=\""
            + THICKNESS.get(rank - 1)
            + "\" d=\""
            + all
            + "\"/>");
  }

  private void legend() {
    int y = HEIGHT - 48;
    text(24, y, 14, INK, "start", "Road class");
    for (int column = 0; column < THICKNESS.size(); column++) {
      int x = 130 + column * 165;
      for (int row = 0; row < 2; row++) {
        lines.add(
            String.format(
                Locale.ROOT,
                "<path stroke-linecap=\"round\" stroke=\"%s\" stroke-width=\"%s\" d=\"M%d %dh36\"/>",
                row == 0 ? AURIA : BOREA,
                THICKNESS.get(column),
                x,
                y - 9 + row * 10));
      }
      text(x + 48, y, 14, INK, "start", Auria.CLASSES.get(column));
    }
    text(24, y + 30, 14, INK, "start", "Country");
    int x = 130;
    for (String[] country : new String[][] {{AURIA, "Auria"}, {BOREA, "Borea"}}) {
      lines.add(
          "<rect x=\"%d\" y=\"%d\" width=\"36\" height=\"12\" rx=\"2\" fill=\"%s\"/>"
              .formatted(x, y + 19, country[0]));
      text(x + 48, y + 30, 14, INK, "start", country[1]);
      x += 165;
    }
    lines.add(
        "<path stroke=\"%s\" stroke-width=\"1.6\" stroke-dasharray=\"8 4 2 4\" d=\"M%d %dh36\"/>"
            .formatted(INK, x, y + 25));
    text(x + 48, y + 30, 14, INK, "start", "Border");
    lines.add(
        "<circle cx=\"%d\" cy=\"%d\" r=\"8\" fill=\"#ffffff\" stroke=\"%s\" stroke-width=\"1.6\"/>"
            .formatted(x + 183, y + 25, INK));
    text(x + 201, y + 30, 14, INK, "start", "Crossing");
    double tenKilometres = 10_000 * PIXELS_PER_METRE;
    lines.add(
        String.format(
            Locale.ROOT,
            "<path fill=\"none\" stroke=\"%s\" stroke-width=\"1.6\" d=\"M%.1f %dv6h%.1fv-6\"/>",
            INK,
            WIDTH - 24 - tenKilometres,
            y + 14,
            tenKilometres));
    text(WIDTH - 24, y + 4, 14, INK, "end", "10 km");
  }

  /** A name on the map, with a white edge so that it can be read above the roads. */
  private void name(int x, int y, String country) {
    lines.add(
        "<text x=\"%d\" y=\"%d\" font-size=\"30\" font-weight=\"600\" fill=\"%s\" stroke=\"#ffffff\" stroke-width=\"7\" stroke-linejoin=\"round\" paint-order=\"stroke\" text-anchor=\"middle\">%s</text>"
            .formatted(x, y, INK, country));
  }

  private void text(double x, double y, int size, String colour, String anchor, String content) {
    lines.add(
        String.format(
            Locale.ROOT,
            "<text x=\"%.1f\" y=\"%.1f\" font-size=\"%d\" fill=\"%s\" text-anchor=\"%s\">%s</text>",
            x,
            y,
            size,
            colour,
            anchor,
            content));
  }

  private static String path(List<Point> line) {
    StringBuilder path = new StringBuilder();
    Point last = null;
    for (int i = 0; i < line.size(); i++) {
      Point at = pixel(line.get(i));
      if (last == null || i == line.size() - 1 || last.distance(at) >= FINEST) {
        path.append(
            String.format(Locale.ROOT, "%s%.1f %.1f", last == null ? "M" : "L", at.x(), at.y()));
        last = at;
      }
    }
    return path.toString();
  }

  private static Point pixel(Point place) {
    return new Point(
        (place.x() - WEST) * PIXELS_PER_METRE + 14, TOP + (NORTH - place.y()) * PIXELS_PER_METRE);
  }
}
