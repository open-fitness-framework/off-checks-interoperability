package org.openfitnessframework.off.checks.interoperability.dataset.internal;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Which names of a reference system have a number; the largest one stands for none. */
class EpsgTest {

  @ParameterizedTest
  @CsvSource({
    "http://www.opengis.net/def/crs/EPSG/0/25832, 25832",
    "urn:ogc:def:crs:EPSG::4258, 4258",
    "urn:ogc:def:crs:EPSG:10.2:4258, 4258",
    "EPSG:4258, 2147483647",
    "https://www.opengis.net/def/crs/EPSG/0/4258, 2147483647",
    "http://www.opengis.net/def/crs/EPSG/0/0, 2147483647",
    "http://www.opengis.net/def/crs/EPSG/0/12345678901, 2147483647",
    "http://www.opengis.net/def/crs/OGC/1.3/CRS84, 2147483647",
    "'', 2147483647"
  })
  void onlyAddressesAndNamesOfTheRegisterCount(String name, int code) {
    assertThat(Epsg.code(name)).isEqualTo(code);
  }
}
