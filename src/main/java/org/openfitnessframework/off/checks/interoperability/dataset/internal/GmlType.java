package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.xml.namespace.QName;
import org.jspecify.annotations.Nullable;
import org.openfitnessframework.off.checks.interoperability.evidence.internal.Part;

/** An object type in a GML file. */
final class GmlType extends TypeReading {

  /** The most direct properties, and the most other nested elements. */
  static final int MAX_ELEMENTS = 1_000;

  private final Map<String, String> namespaces;
  private final GmlNode root = GmlNode.root();
  private final Set<GmlNode> touched = new LinkedHashSet<>();
  private final Set<GmlNode> bound = new LinkedHashSet<>();
  private int direct;
  private int nested;

  GmlType(String file, String source, Map<String, String> namespaces) {
    super(file, source);
    this.namespaces = namespaces;
  }

  /** An id is only unique within its file. */
  @Override
  boolean canLinkTo(TypeReading target) {
    return file().equals(target.file());
  }

  @Override
  List<String> names() {
    return List.of(source(), source().substring(source().indexOf(':') + 1));
  }

  GmlNode root() {
    return root;
  }

  /** A name with a prefix, or {@code null} if it has another form. */
  static @Nullable QName split(String written) {
    int colon = written.indexOf(':');
    String prefix = written.substring(0, Math.max(0, colon));
    String local = written.substring(colon + 1);
    return Xml.isNcName(prefix) && Xml.isNcName(local) ? new QName("", local, prefix) : null;
  }

  @Override
  @Nullable Slot find(String written, DataErrors errors, DataErrors.Spot spot) {
    String[] steps = written.split("/", -1);
    List<QName> names = new ArrayList<>();
    for (int i = 0; i < steps.length; i++) {
      boolean isAttribute = steps[i].startsWith("@");
      QName name = split(isAttribute ? steps[i].substring(1) : steps[i]);
      if (name == null || (isAttribute && i < steps.length - 1)) {
        errors.add(DataRule.PATH, spot);
        return null;
      }
      names.add(name);
    }
    for (QName name : names) {
      if (!namespaces.containsKey(name.getPrefix())) {
        errors.add(DataRule.PREFIX, spot, Part.name(name.getPrefix()));
        return null;
      }
    }
    GmlNode node = root;
    for (int i = 0; i < steps.length; i++) {
      QName name = names.get(i);
      String prefix = name.getPrefix();
      QName qname = new QName(namespaces.get(prefix), name.getLocalPart());
      String shown = prefix + ":" + name.getLocalPart();
      if (steps[i].startsWith("@")) {
        node = node.addAttribute(qname, shown);
      } else {
        boolean isNew = node == root && node.child(qname) == null;
        direct += isNew ? 1 : 0;
        node = node.addChild(qname, shown);
      }
    }
    node.markNamed();
    bound.add(node);
    return node;
  }

  @Override
  @Nullable Slot containerOf(Slot slot) {
    return ((GmlNode) slot).property();
  }

  /** The place of an element in the data, which may be new. */
  GmlNode child(GmlNode node, QName qname) throws StopReading {
    GmlNode child = node.child(qname);
    if (child == null) {
      boolean isDirect = node == root;
      if ((isDirect ? direct : nested) == MAX_ELEMENTS) {
        throw new StopReading(
            isDirect ? DataRule.LIMIT_ELEMENTS : DataRule.LIMIT_NESTED, source(), null);
      }
      if (isDirect) {
        direct++;
      } else {
        nested++;
      }
      child = node.addChild(qname, qname.getLocalPart());
    }
    return child;
  }

  void touch(GmlNode node) {
    touched.add(node);
  }

  /** An empty property says why, which also holds for the places in it. */
  void reason(GmlNode node) {
    List<GmlNode> nodes = new ArrayList<>();
    node.spreadReason(nodes);
    touched.addAll(nodes);
  }

  void clear() {
    touched.forEach(Slot::clear);
    touched.clear();
  }

  @Override
  Collection<GmlNode> current() {
    return touched;
  }

  @Override
  List<String> neverFound() {
    return objects() == 0
        ? List.of()
        : bound.stream().filter(n -> !n.isFound()).map(GmlNode::path).toList();
  }

  @Override
  List<ElementView> elements() {
    Map<GmlNode, List<String>> elements = new LinkedHashMap<>();
    bound.forEach(node -> elements.put(node, new ArrayList<>()));
    List<GmlNode> all = root.all();
    for (GmlNode node : all) {
      if (node.isElement() && node.isFound()) {
        elements.putIfAbsent(node, new ArrayList<>());
      }
    }
    Map<GmlNode, List<UnnamedPart>> leftOut = new HashMap<>();
    for (GmlNode node : all) {
      GmlNode container = node.container();
      if (!node.isElement() && node.isFound() && container != null) {
        List<String> names = elements.get(container);
        if (names != null) {
          names.add(node.path());
        }
        if (node.isLeftOut()) {
          leftOut
              .computeIfAbsent(container, c -> new ArrayList<>())
              .add(new UnnamedPart(node.path(), node.withValue()));
        }
      }
    }
    return elements.entrySet().stream()
        .map(e -> {
          GmlNode container = e.getKey().container();
          return e.getKey()
              .view(
                  container == null ? null : container.path(),
                  objects(),
                  e.getValue(),
                  leftOut.getOrDefault(e.getKey(), List.of()));
        })
        .toList();
  }
}
