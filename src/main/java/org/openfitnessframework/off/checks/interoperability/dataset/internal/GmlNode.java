package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
  String path() {
    return parent == null || parent.parent == null ? name : parent.path() + "/" + name;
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
