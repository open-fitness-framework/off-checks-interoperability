package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.xml.namespace.QName;
import org.jspecify.annotations.Nullable;

/**
 * An element or attribute at a place below an object in GML. The root is the object itself. Nodes
 * come from the paths of the description and from the data.
 */
final class GmlNode extends Slot {

  private final @Nullable GmlNode parent;
  private final boolean attribute;
  private final Map<QName, GmlNode> children = new LinkedHashMap<>();
  private final Map<QName, GmlNode> attributes = new LinkedHashMap<>();
  private String name;
  private boolean named;
  private boolean insideGeometry;
  private @Nullable Boolean divided;
  private @Nullable Boolean watched;

  private GmlNode(@Nullable GmlNode parent, boolean attribute, String name) {
    this.parent = parent;
    this.attribute = attribute;
    this.name = name;
  }

  static GmlNode root() {
    return new GmlNode(null, false, "");
  }

  @Nullable GmlNode child(QName qname) {
    return children.get(qname);
  }

  GmlNode addChild(QName qname, String written) {
    return children.computeIfAbsent(qname, q -> new GmlNode(this, false, written));
  }

  GmlNode addAttribute(QName qname, String written) {
    return attributes.computeIfAbsent(qname, q -> new GmlNode(this, true, "@" + written));
  }

  Map<QName, GmlNode> attributes() {
    return attributes;
  }

  /** The description names exactly this place. */
  void markNamed() {
    named = true;
  }

  boolean isNamed() {
    return named;
  }

  /** An element of its own: a direct property, or a place that the description names. */
  boolean isElement() {
    return named || isDirect();
  }

  boolean isDirect() {
    return parent != null && parent.parent == null && !attribute;
  }

  /** The first object with this place decides how the data writes its name. */
  void markFound(String prefix, String local) {
    if (!isFound()) {
      name = (attribute ? "@" : "") + (prefix.isEmpty() ? local : prefix + ":" + local);
      markFound();
    }
  }

  /** The path from the object. */
  @Override
  String path() {
    return parent == null || parent.parent == null ? name : parent.path() + "/" + name;
  }

  @Override
  List<String> names() {
    String alone = name.substring(Math.max(name.indexOf('@'), name.indexOf(':')) + 1);
    return Stream.of(path(), name, alone).distinct().toList();
  }

  void markInsideGeometry() {
    insideGeometry = true;
  }

  /** The description names a place in it. Does not change any more once objects are read. */
  private boolean isDivided() {
    if (divided == null) {
      divided = all().stream().anyMatch(GmlNode::isNamed);
    }
    return divided;
  }

  /**
   * An element that the description leaves out although it names other places in the same property,
   * so that it matters whether it has a value.
   */
  boolean isWatched() {
    if (watched == null) {
      GmlNode around = container();
      watched =
          !attribute
              && !isElement()
              && around != null
              && around.isDivided()
              && all().stream().noneMatch(n -> n.named && !n.attribute);
    }
    return watched;
  }

  /** Whether it is watched and has a value of its own, not only parts with values. */
  boolean isLeftOut() {
    return withValue() > 0
        && isWatched()
        && children.values().stream().noneMatch(c -> c.isFound() && !c.insideGeometry);
  }

  /** The closest element of its own around this one. */
  @Nullable GmlNode container() {
    GmlNode node = parent;
    while (node != null && !node.isElement()) {
      node = node.parent;
    }
    return node;
  }

  /** The direct property that contains this place, or {@code null} for the property itself. */
  @Nullable GmlNode property() {
    GmlNode node = this;
    while (node.parent != null && node.parent.parent != null) {
      node = node.parent;
    }
    return node == this ? null : node;
  }

  /** The reason why this place is empty is also the reason for all places in it. */
  void spreadReason(List<GmlNode> touched) {
    touched.add(this);
    markReason();
    attributes.values().forEach(a -> a.spreadReason(touched));
    children.values().forEach(c -> c.spreadReason(touched));
  }

  /** All places below this one, each before those in it. */
  List<GmlNode> all() {
    List<GmlNode> result = new ArrayList<>();
    collect(result);
    return result;
  }

  private void collect(List<GmlNode> result) {
    for (Map<QName, GmlNode> places : List.of(attributes, children)) {
      for (GmlNode node : places.values()) {
        result.add(node);
        node.collect(result);
      }
    }
  }
}
