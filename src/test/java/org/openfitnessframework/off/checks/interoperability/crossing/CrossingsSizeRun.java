package org.openfitnessframework.off.checks.interoperability.crossing;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.openfitnessframework.off.core.canon.Digests;
import org.openfitnessframework.off.core.json.JsonNumber;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.engine.spi.CheckResult;

/** Runs a check of crossings in a process of its own and prints how long that took. */
final class CrossingsSizeRun {

  private CrossingsSizeRun() {}

  public static void main(String[] args) throws Exception {
    byte[] list = Files.readAllBytes(Path.of(args[1]));
    byte[] model = Crossings.CLASS_MODEL.getBytes(UTF_8);
    ArtifactRef listRef = new ArtifactRef(Crossings.LIST_ID, Digests.sha256(list));
    ArtifactRef modelRef = new ArtifactRef(Crossings.MODEL_ID, Digests.sha256(model));
    boolean comparesClasses = args[3].equals("comparable-crossing-classes");
    JsonObject parameters =
        new JsonObject(
            Map.of(
                "crossings",
                listRef.toJson(),
                "links",
                modelRef.toJson(),
                comparesClasses ? "codeList" : "toleranceMetres",
                comparesClasses ? new JsonString(Crossings.CODE_LIST) : new JsonNumber("5"),
                "searchRadiusMetres",
                new JsonNumber("50")));
    long start = System.nanoTime();
    CheckResult.Measurement result =
        Crossings.execute(
            Path.of(args[0]),
            Path.of(args[2]),
            parameters,
            Map.of(listRef, list, modelRef, model),
            null);
    System.out.println("milliseconds=" + (System.nanoTime() - start) / 1_000_000);
    System.out.println(result.value() + " " + result.details());
  }
}
