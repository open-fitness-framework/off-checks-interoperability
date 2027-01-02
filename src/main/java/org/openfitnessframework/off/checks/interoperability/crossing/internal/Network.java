package org.openfitnessframework.off.checks.interoperability.crossing.internal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.TreeMap;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.DatasetView;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Ends;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Fingerprint;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LineCode;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.LocatedGeometry;
import org.openfitnessframework.off.checks.interoperability.dataset.internal.Position;
import org.openfitnessframework.off.checks.interoperability.description.internal.ObjectType;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Place;

/**
 * The links of one dataset: which of them are connected, and which of their ends belong to a
 * crossing. Two links are connected if they name the same node; where the node is, or whether it is
 * in the data at all, does not matter.
 */
public final class Network {

  /**
   * An end of a link that belongs to a crossing.
   *
   * @param link the number of the link, in the order of the data
   * @param type the position of its object type in the description
   * @param object the address of the link
   * @param position where the end is
   * @param toCrossing how far it is from the crossing, in metres
   * @param linkClass the class of the link, if the check compares classes
   */
  record End(
      int link,
      int type,
      Part.Address object,
      Position position,
      double toCrossing,
      LinkClass linkClass) {}

  /**
   * Links in a reference system that cannot be converted.
   *
   * @param type the position of their object type in the description
   * @param system the EPSG code; empty if none is stated or recognised
   */
  record Unsupported(int type, OptionalInt system) {}

  private static final Comparator<Unsupported> ORDER =
      Comparator.comparingInt(Unsupported::type)
          .thenComparingInt(u -> u.system().orElse(Integer.MAX_VALUE));

  private final DatasetView dataset;
  private final LinkModel model;
  private final CrossingSearch search;
  private final Map<Integer, List<End>> ends = new HashMap<>();
  private final Map<Unsupported, Long> unsupported = new TreeMap<>(ORDER);
  private final Map<Fingerprint, Integer> firstByNode = new HashMap<>();
  private int[] parents = new int[1_024];
  private int links;
  private long withoutEnds;
  private @Nullable Place firstWithoutEnds;

  // after reading: by the first link of each part, how many links it has
  private int[] sizes = new int[0];
  private int main = -1;
  private int parts;

  private Network(DatasetView dataset, LinkModel model, CrossingSearch search) {
    this.dataset = dataset;
    this.model = model;
    this.search = search;
  }

  /**
   * Whether a dataset has an object type with the model of the links.
   *
   * @param dataset the dataset
   * @param id the address of the model
   * @return whether it is a network, if only an empty one
   */
  static boolean isIn(DatasetView dataset, String id) {
    return dataset.objectTypes().stream()
        .flatMap(type -> type.description().model().stream())
        .anyMatch(model -> model.id().equals(id));
  }

  /**
   * Reads the network of a dataset. All object types with the model are one network.
   *
   * @param dataset the dataset
   * @param model the model of the links, which can be used
   * @param search the crossings
   * @return the network
   * @throws IOException if the data cannot be read again; the check lets it pass
   * @throws InterruptedException if the check was interrupted
   */
  static Network read(DatasetView dataset, LinkModel model, CrossingSearch search)
      throws IOException, InterruptedException {
    Network network = new Network(dataset, model, search);
    dataset.lines(model.request().orElseThrow(), network::add);
    network.finish();
    return network;
  }

  private void add(
      int type,
      Part.Address object,
      List<LocatedGeometry> geometries,
      List<String> nodes,
      List<LineCode> codes) {
    int link = links++;
    if (link == parents.length) {
      parents = Arrays.copyOf(parents, link * 2);
    }
    parents[link] = link;
    for (String node : nodes) {
      Integer other = firstByNode.putIfAbsent(Fingerprint.of(node), link);
      if (other != null) {
        join(other, link);
      }
    }
    for (LocatedGeometry geometry : geometries) {
      if (geometry.fit() == LocatedGeometry.Fit.SYSTEM_NOT_SUPPORTED
          || geometry.fit() == LocatedGeometry.Fit.SYSTEM_UNKNOWN) {
        unsupported.merge(new Unsupported(type, geometry.system()), 1L, Long::sum);
        return;
      }
    }
    Optional<Ends> line = geometries.size() == 1 ? geometries.getFirst().ends() : Optional.empty();
    if (line.isEmpty()) {
      withoutEnds++;
      if (firstWithoutEnds == null) {
        firstWithoutEnds = place(type, object);
      }
      return;
    }
    Position first = line.get().first();
    Position last = line.get().last();
    int atFirst = search.find(first);
    int atLast = search.find(last);
    if (atFirst < 0 && atLast < 0) {
      return;
    }
    LinkClass linkClass = model.linkClass(codes);
    if (atFirst == atLast) {
      double toFirst = search.distance(atFirst, first);
      double toLast = search.distance(atLast, last);
      boolean isLast = toLast < toFirst;
      Position nearer = isLast ? last : first;
      keep(atFirst, new End(link, type, object, nearer, isLast ? toLast : toFirst, linkClass));
      return;
    }
    if (atFirst >= 0) {
      double distance = search.distance(atFirst, first);
      keep(atFirst, new End(link, type, object, first, distance, linkClass));
    }
    if (atLast >= 0) {
      double distance = search.distance(atLast, last);
      keep(atLast, new End(link, type, object, last, distance, linkClass));
    }
  }

  private void keep(int crossing, End end) {
    ends.computeIfAbsent(crossing, c -> new ArrayList<>()).add(end);
  }

  /** Puts two links into one part, which is known by its first link. */
  private void join(int one, int other) {
    int a = part(one);
    int b = part(other);
    parents[Math.max(a, b)] = Math.min(a, b);
  }

  /** The first link of the part that a link belongs to. */
  private int part(int link) {
    int at = link;
    while (parents[at] != at) {
      parents[at] = parents[parents[at]];
      at = parents[at];
    }
    return at;
  }

  private void finish() {
    firstByNode.clear();
    sizes = new int[links];
    for (int link = 0; link < links; link++) {
      sizes[part(link)]++;
    }
    for (int link = 0; link < links; link++) {
      parts += sizes[link] > 0 ? 1 : 0;
      // of several with the same number, the one with the first link
      main = main < 0 || sizes[link] > sizes[main] ? link : main;
    }
  }

  /** The folder of the dataset. */
  Place folder() {
    return Place.folder(dataset.description().path());
  }

  /** The place of a link, with the folder of its dataset. */
  Place place(End end) {
    return place(end.type(), end.object());
  }

  private Place place(int type, Part.Address object) {
    return place(type).object(object);
  }

  /** The place of an object type. */
  Place place(int type) {
    ObjectType description = dataset.objectTypes().get(type).description();
    return folder().in(description.file()).type(description.source());
  }

  /** The ends that belong to a crossing, in the order of the data. */
  List<End> ends(int crossing) {
    return ends.getOrDefault(crossing, List.of());
  }

  /** Whether the link of an end belongs to the largest connected part. */
  boolean isOnMainNetwork(End end) {
    return part(end.link()) == main;
  }

  /** How many links are connected with that of an end, itself included. */
  int linksInPart(End end) {
    return sizes[part(end.link())];
  }

  /** How many parts are not connected with the main network. */
  int separateParts() {
    return Math.max(0, parts - 1);
  }

  long withoutEnds() {
    return withoutEnds;
  }

  /** The first link without usable ends, or {@code null}. */
  @Nullable Place firstWithoutEnds() {
    return firstWithoutEnds;
  }

  /** The number of links by object type and reference system that cannot be converted. */
  Map<Unsupported, Long> unsupported() {
    return unsupported;
  }
}
