package org.openfitnessframework.off.checks.interoperability.e2e;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.openfitnessframework.off.checks.interoperability.plugin.SamplePlugin;
import org.openfitnessframework.off.core.Validation;
import org.openfitnessframework.off.core.canon.Jcs;
import org.openfitnessframework.off.core.definition.DefinitionEntry;
import org.openfitnessframework.off.core.definition.RecordCheck;
import org.openfitnessframework.off.core.definition.ReportContext;
import org.openfitnessframework.off.core.definition.SupportedDefinitions;
import org.openfitnessframework.off.core.jose.InMemoryKeyLookup;
import org.openfitnessframework.off.core.jose.P256PublicKey;
import org.openfitnessframework.off.core.jose.ReportVerifier;
import org.openfitnessframework.off.core.jose.VerifiedReport;
import org.openfitnessframework.off.core.json.JsonArray;
import org.openfitnessframework.off.core.json.JsonObject;
import org.openfitnessframework.off.core.json.JsonString;
import org.openfitnessframework.off.core.json.JsonValue;
import org.openfitnessframework.off.core.json.OffJson;
import org.openfitnessframework.off.core.model.ArtifactRef;
import org.openfitnessframework.off.core.model.AssertionRecord;
import org.openfitnessframework.off.core.model.FitnessReport;

/**
 * Verifies the reports of the released engine with off-core: the signature with the issuer's public
 * key, the structure, and every record against its definition.
 */
final class Reports {

  /** The definitions the released engine is asked for. */
  static final List<String> DEFINITIONS = List.of("row-count", "numbers-only");

  /** The same as references. */
  static List<ArtifactRef> sampleDefinitions() {
    return DEFINITIONS.stream().map(SamplePlugin::definition).toList();
  }

  private final String kid;
  private final P256PublicKey key;

  private Reports(String kid, P256PublicKey key) {
    this.kid = kid;
    this.key = key;
  }

  /**
   * The single key of a JWKS ({@code ofe keys export-jwks} or {@code /.well-known/jwks.json}).
   *
   * @param jwks the JWKS bytes
   * @return the verifier for that key
   */
  static Reports fromJwks(byte[] jwks) {
    List<JsonValue> keys = ((JsonArray) member(OffJson.parse(jwks).value(), "keys")).elements();
    if (keys.size() != 1) {
      throw new AssertionError("the JWKS must hold exactly one key, it holds " + keys.size());
    }
    JsonValue jwk = keys.getFirst();
    return new Reports(
        text(jwk, "kid"), P256PublicKey.fromCoordinates(text(jwk, "x"), text(jwk, "y")));
  }

  /**
   * A member of a JSON object.
   *
   * @param object the object
   * @param name the member, which must exist
   * @return its value
   */
  static JsonValue member(JsonValue object, String name) {
    return Objects.requireNonNull(((JsonObject) object).members().get(name), name);
  }

  /**
   * A text member of a JSON object.
   *
   * @param object the object
   * @param name the member, which must exist
   * @return its text
   */
  static String text(JsonValue object, String name) {
    return ((JsonString) member(object, name)).value();
  }

  /**
   * Verifies a report.
   *
   * @param jws the report as issued
   * @return the verified report
   * @throws AssertionError with the violations if anything fails
   */
  VerifiedReport verify(String jws) {
    return verify(
        jws,
        DEFINITIONS.stream()
            .map(d ->
                DefinitionEntry.genericOnly(
                    SamplePlugin.definition(d), SamplePlugin.definitionBytes(d)))
            .toList());
  }

  /**
   * Verifies a report about other definitions.
   *
   * @param jws the report as issued
   * @param entries the definitions with their documents
   * @return the verified report
   * @throws AssertionError with the violations if anything fails
   */
  VerifiedReport verify(String jws, List<DefinitionEntry> entries) {
    Validation<VerifiedReport> verified =
        ReportVerifier.verify(
            jws.getBytes(UTF_8), InMemoryKeyLookup.of(CommandLine.ISSUER, kid, key));
    if (!verified.isValid()) {
      throw new AssertionError("the report does not verify: " + verified.violations());
    }
    FitnessReport report = verified.value().credential().offReport();
    Validation<SupportedDefinitions> definitions = SupportedDefinitions.build(entries);
    for (AssertionRecord record : report.assertions()) {
      if (definitions.value().checkRecord(record, ReportContext.of(report))
          instanceof RecordCheck.Excluded excluded) {
        throw new AssertionError(
            "record " + record.id() + " fails its definition: " + excluded.problems());
      }
    }
    return verified.value();
  }

  /**
   * The records of a report as JCS text without their ids, in report order: what the command line
   * and the check runner must agree on. Records carry no times and no signatures.
   *
   * @param report the verified report
   * @return one text per record
   */
  static List<String> comparableRecords(VerifiedReport report) {
    List<String> records = new ArrayList<>();
    for (AssertionRecord record : report.credential().offReport().assertions()) {
      Map<String, JsonValue> members = new LinkedHashMap<>(record.toJson().members());
      members.remove("id");
      records.add(new String(Jcs.write(new JsonObject(members)).value(), UTF_8));
    }
    return records;
  }
}
