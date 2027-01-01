<?xml version="1.0" encoding="UTF-8"?>
<!-- An invented network of five road links and four road nodes. -->
<wfs:FeatureCollection timeStamp="2027-01-01T00:00:00Z" numberMatched="17" numberReturned="17"
    xmlns:wfs="http://www.opengis.net/wfs/2.0"
    xmlns:gml="http://www.opengis.net/gml/3.2"
    xmlns:xlink="http://www.w3.org/1999/xlink"
    xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
    xmlns:base="http://inspire.ec.europa.eu/schemas/base/4.0"
    xmlns:net="http://inspire.ec.europa.eu/schemas/net/5.0"
    xmlns:tn="http://inspire.ec.europa.eu/schemas/tn/5.0"
    xmlns:tn-ro="http://inspire.ec.europa.eu/schemas/tn-ro/5.0"
    xsi:schemaLocation="http://www.opengis.net/wfs/2.0 http://schemas.opengis.net/wfs/2.0/wfs.xsd
      http://inspire.ec.europa.eu/schemas/tn-ro/5.0 http://inspire.ec.europa.eu/schemas/tn-ro/5.0/RoadTransportNetwork.xsd">
  <wfs:member>
    <tn-ro:RoadLink gml:id="L1">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>L1</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:centrelineGeometry>
        <gml:LineString gml:id="L1.line" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:posList>50.00 15.00 50.00 15.02</gml:posList>
        </gml:LineString>
      </net:centrelineGeometry>
      <net:fictitious>false</net:fictitious>
      <net:endNode xlink:href="#N2"/>
      <net:startNode xlink:href="#N1"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
    </tn-ro:RoadLink>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadLink gml:id="L2">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>L2</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:centrelineGeometry>
        <gml:LineString gml:id="L2.line" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:posList>50.00 15.02 50.00 15.04</gml:posList>
        </gml:LineString>
      </net:centrelineGeometry>
      <net:fictitious>false</net:fictitious>
      <net:endNode xlink:href="#N4"/>
      <net:startNode xlink:href="#N2"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
    </tn-ro:RoadLink>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadLink gml:id="L3">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>L3</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:centrelineGeometry>
        <gml:LineString gml:id="L3.line" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:posList>50.00 15.02 50.01 15.02</gml:posList>
        </gml:LineString>
      </net:centrelineGeometry>
      <net:fictitious>false</net:fictitious>
      <net:endNode xlink:href="#N3"/>
      <net:startNode xlink:href="#N2"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
    </tn-ro:RoadLink>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadLink gml:id="L4">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>L4</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:centrelineGeometry>
        <gml:LineString gml:id="L4.line" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:posList>50.00 15.00 50.01 15.02</gml:posList>
        </gml:LineString>
      </net:centrelineGeometry>
      <net:fictitious>false</net:fictitious>
      <net:endNode xlink:href="#N3"/>
      <net:startNode xlink:href="#N1"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
    </tn-ro:RoadLink>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadLink gml:id="L5">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>L5</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:centrelineGeometry>
        <gml:LineString gml:id="L5.line" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:posList>50.01 15.02 50.00 15.04</gml:posList>
        </gml:LineString>
      </net:centrelineGeometry>
      <net:fictitious>false</net:fictitious>
      <net:endNode xlink:href="#N4"/>
      <net:startNode xlink:href="#N3"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
    </tn-ro:RoadLink>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadNode gml:id="N1">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>N1</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:geometry>
        <gml:Point gml:id="N1.point" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:pos>50.00 15.00</gml:pos>
        </gml:Point>
      </net:geometry>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:formOfRoadNode xlink:href="http://inspire.ec.europa.eu/codelist/FormOfRoadNodeValue/pseudoNode"/>
    </tn-ro:RoadNode>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadNode gml:id="N2">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>N2</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:geometry>
        <gml:Point gml:id="N2.point" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:pos>50.00 15.02</gml:pos>
        </gml:Point>
      </net:geometry>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:formOfRoadNode xlink:href="http://inspire.ec.europa.eu/codelist/FormOfRoadNodeValue/junction"/>
    </tn-ro:RoadNode>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadNode gml:id="N3">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>N3</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:geometry>
        <gml:Point gml:id="N3.point" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:pos>50.01 15.02</gml:pos>
        </gml:Point>
      </net:geometry>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:formOfRoadNode xlink:href="http://inspire.ec.europa.eu/codelist/FormOfRoadNodeValue/junction"/>
    </tn-ro:RoadNode>
  </wfs:member>
  <wfs:member>
    <tn-ro:RoadNode gml:id="N4">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>N4</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:geometry>
        <gml:Point gml:id="N4.point" srsName="http://www.opengis.net/def/crs/EPSG/0/4258">
          <gml:pos>50.00 15.04</gml:pos>
        </gml:Point>
      </net:geometry>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:formOfRoadNode xlink:href="http://inspire.ec.europa.eu/codelist/FormOfRoadNodeValue/pseudoNode"/>
    </tn-ro:RoadNode>
  </wfs:member>
  <wfs:member>
    <tn-ro:FunctionalRoadClass gml:id="C1">
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L1"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L2"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:functionalClass xlink:href="http://inspire.ec.europa.eu/codelist/FunctionalRoadClassValue/mainRoad"/>
    </tn-ro:FunctionalRoadClass>
  </wfs:member>
  <wfs:member>
    <tn-ro:FunctionalRoadClass gml:id="C2">
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L3"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L4"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L5"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:functionalClass xlink:href="http://inspire.ec.europa.eu/codelist/FunctionalRoadClassValue/firstClass"/>
    </tn-ro:FunctionalRoadClass>
  </wfs:member>
  <wfs:member>
    <tn-ro:FormOfWay gml:id="F1">
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L1"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L2"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:formOfWay xlink:href="http://inspire.ec.europa.eu/codelist/FormOfWayValue/motorway"/>
    </tn-ro:FormOfWay>
  </wfs:member>
  <wfs:member>
    <tn-ro:FormOfWay gml:id="F2">
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L3"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L4"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:networkRef>
        <net:NetworkReference>
          <net:element xlink:href="#L5"/>
        </net:NetworkReference>
      </net:networkRef>
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:formOfWay xlink:href="http://inspire.ec.europa.eu/codelist/FormOfWayValue/singleCarriageway"/>
    </tn-ro:FormOfWay>
  </wfs:member>
  <wfs:member>
    <tn-ro:Road gml:id="R1">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>R1</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:link xlink:href="#L1"/>
      <net:link xlink:href="#L2"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:nationalRoadCode>A1</tn-ro:nationalRoadCode>
    </tn-ro:Road>
  </wfs:member>
  <wfs:member>
    <tn-ro:Road gml:id="R2">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>R2</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:link xlink:href="#L3"/>
      <net:link xlink:href="#L4"/>
      <net:link xlink:href="#L5"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:nationalRoadCode>12</tn-ro:nationalRoadCode>
    </tn-ro:Road>
  </wfs:member>
  <wfs:member>
    <tn-ro:ERoad gml:id="E1">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>E1</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:link xlink:href="#L1"/>
      <net:link xlink:href="#L2"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:europeanRouteNumber>E50</tn-ro:europeanRouteNumber>
    </tn-ro:ERoad>
  </wfs:member>
  <wfs:member>
    <tn-ro:ERoad gml:id="E2">
      <net:beginLifespanVersion>2027-01-01T00:00:00Z</net:beginLifespanVersion>
      <net:inspireId>
        <base:Identifier>
          <base:localId>E2</base:localId>
          <base:namespace>https://example.org/roads</base:namespace>
        </base:Identifier>
      </net:inspireId>
      <net:inNetwork xsi:nil="true" nilReason="unknown"/>
      <net:link xlink:href="#L3"/>
      <net:link xlink:href="#L4"/>
      <net:link xlink:href="#L5"/>
      <tn:validFrom xsi:nil="true" nilReason="unknown"/>
      <tn-ro:europeanRouteNumber>E55</tn-ro:europeanRouteNumber>
    </tn-ro:ERoad>
  </wfs:member>
</wfs:FeatureCollection>
