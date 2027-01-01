package org.openfitnessframework.off.checks.interoperability.description.internal;

import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonPointer;

/**
 * A place in a JSON document. The JSON Pointer is built only for an error that is reported, so that
 * long names cost nothing while reading.
 */
final class Node {

  static final Node ROOT = new Node(null, "", 0, null);

  private final @Nullable Node parent;
  private final String token;
  private final int depth;
  private final @Nullable JsonObject container;
  private int index;

  private Node(@Nullable Node parent, String token, int index, @Nullable JsonObject container) {
    this.parent = parent;
    this.token = token;
    this.index = index;
    this.container = container;
    this.depth = parent == null ? 0 : parent.depth + 1;
  }

  /** The member of an object; its position is looked up when it is needed. */
  Node member(JsonObject object, String name) {
    return new Node(this, name, -1, object);
  }

  /** The member of an object at a known position. */
  Node member(String name, int position) {
    return new Node(this, name, position, null);
  }

  Node element(int position) {
    return new Node(this, Integer.toString(position), position, null);
  }

  String pointer() {
    StringBuilder text = new StringBuilder();
    write(text);
    return text.toString();
  }

  private void write(StringBuilder text) {
    if (parent != null) {
      parent.write(text);
      text.append('/').append(JsonPointer.escape(token));
    }
  }

  private int index() {
    if (index < 0 && container != null) {
      index = 0;
      for (String name : container.members().keySet()) {
        if (name.equals(token)) {
          break;
        }
        index++;
      }
    }
    return index;
  }

  /** Document order: an object before its members, members as they stand in the file. */
  static int compare(Node a, Node b) {
    int common = Math.min(a.depth, b.depth);
    Node x = a.up(common);
    Node y = b.up(common);
    int order = Integer.compare(a.depth, b.depth);
    while (x != y && x.parent != null && y.parent != null) {
      int byIndex = Integer.compare(x.index(), y.index());
      if (byIndex != 0) {
        order = byIndex;
      }
      x = x.parent;
      y = y.parent;
    }
    return order;
  }

  private Node up(int level) {
    Node node = this;
    while (node.depth > level && node.parent != null) {
      node = node.parent;
    }
    return node;
  }
}
