package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import java.nio.file.Path;

/** Reads a dataset in a process of its own and prints how long that took. */
final class SizeRun {

  private SizeRun() {}

  public static void main(String[] args) throws Exception {
    Path folder = Path.of(args[0]);
    var context = Data.context(folder);
    long start = System.nanoTime();
    DataResult result = DataReader.read(context);
    long time = System.nanoTime() - start;
    DatasetView view =
        result instanceof ValidData valid ? valid.datasets().getFirst() : Data.view(folder);
    ObjectTypeView type = view.objectTypes().getFirst();
    System.out.println("milliseconds=" + time / 1_000_000);
    System.out.println("objects=" + type.objects());
    System.out.println("elements=" + type.elements().size());
    for (ValueView value : type.values()) {
      System.out.println(
          value.element().path() + "=" + value.counts() + " codes " + value.codes().size());
    }
  }
}
