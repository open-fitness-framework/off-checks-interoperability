package org.openfitnessframework.off.checks.interoperability.example;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;

/** What the generator does with difficult sources (PROJ-9 EC-1 to EC-3). */
class SelectionTest {

  private static final Point A = new Point(0, 0);
  private static final Point B = new Point(1000, 0);
  private static final Point C = new Point(1000, 1000);
  private static final Point D = new Point(0, 1000);

  private static Link link(int rank, Point... line) {
    return new Link(rank, 0, List.of(line));
  }

  @Test
  void onlyTheConnectedPartWithTheCrossingsStays() {
    Link crossing = new Link(4, 1, List.of(A, new Point(0, -1000)));
    Link connected = link(2, A, B);
    Link island = link(1, C, D);
    assertThat(Selection.of(List.of(island, connected, crossing), 10))
        .containsExactly(connected, crossing);
  }

  @Test
  void crossingsInDifferentPartsAreRefused() {
    Link one = new Link(4, 1, List.of(A, B));
    Link two = new Link(4, 2, List.of(C, D));
    assertThatThrownBy(() -> Selection.of(List.of(one, two), 10))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void theLowestClassesAreLeftOutFirstAndTheRestStaysConnected() {
    Link crossing = new Link(4, 1, List.of(A, new Point(0, -1000)));
    Link main = link(1, A, B);
    Link bridge = link(4, B, C);
    Link behind = link(2, C, D);
    Link third = link(3, A, C);
    Link fourth = link(4, D, A);
    List<Link> all = List.of(crossing, main, bridge, behind, third, fourth);
    // the two of class 4 can go, because other links still connect what is left
    assertThat(Selection.of(all, 4)).containsExactly(crossing, main, behind, third);
    assertThat(Selection.of(all, 5)).containsExactly(crossing, main, behind, third, fourth);
    // without class 3, only the links of class 4 would connect the rest; they are gone already
    assertThat(Selection.of(all, 3)).containsExactly(crossing, main, third);
  }

  @Test
  void theLastStretchIsBentToTheCrossingAndTheRestStays() {
    Link link = new Link(3, 1, List.of(A, new Point(600, 0), new Point(900, 0), B));
    Link bent = link.endingAt(new Point(1000, 10), 400);
    assertThat(bent.line()).startsWith(A, new Point(600, 0)).endsWith(new Point(1000, 10));
    assertThat(bent.line().get(2).y()).isCloseTo(7.5, within(1e-9));
    // in a long last segment the bend begins at a point of its own
    Link straight = new Link(3, 1, List.of(A, B));
    assertThat(straight.endingAt(new Point(1000, 10), 400).line())
        .containsExactly(A, new Point(600, 0), new Point(1000, 10));
  }

  @Test
  void aShortenedLinkEndsBeforeItsOldEnd() {
    Link link = link(3, A, new Point(900, 0), B);
    assertThat(link.shortened(15).line()).containsExactly(A, new Point(900, 0), new Point(985, 0));
    assertThatThrownBy(() -> link.shortened(100)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void roadsThatCrossWithoutJunctionGetNoNode() {
    Nodes nodes = Nodes.of(List.of(link(1, A, C), link(2, B, D)));
    assertThat(nodes.places()).containsExactly(A, C, B, D);
    assertThat(nodes.degree(A)).isEqualTo(1);
  }

  @Test
  void aRoadGoesStraightOnAndKeepsItsClass() {
    Link first = link(2, A, B);
    Link straight = link(2, B, new Point(2000, 100));
    Link turning = link(2, B, C);
    Link other = link(3, new Point(2000, 100), new Point(3000, 100));
    assertThat(Road.of(List.of(first, turning, straight, other)))
        .extracting(Road::links)
        .containsExactly(List.of(first, straight), List.of(turning), List.of(other));
  }
}
