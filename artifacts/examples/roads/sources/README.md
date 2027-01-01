# Road shapes for Auria and Borea

Main and local roads on both sides of the Czech–Austrian border. They are the raw material for the invented countries Auria and Borea (PROJ-9). **The countries are invented. Gaps and mistakes in their data are added by this project and say nothing about the data of the sources.**

| File | Made from | Terms | Credit |
|---|---|---|---|
| `auria.geojson` | [Data50](https://atom.cuzk.gov.cz/Data50/Data50.xml), layer `SilniceDalnice`, of the Czech Office for Surveying, Mapping and Cadastre (ČÚZK), as of 19 November 2026 | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/), the licence of ČÚZK for its open data | © ČÚZK |
| `borea.geojson` | road links and functional road classes of the Austrian transport graph GIP, published by ÖVDAT as INSPIRE services: [state roads of Lower Austria](https://haleconnect.com/ows/services/org.789.f2780e02-8f1a-4bd1-b3da-7fc6ab3b82c1_wfs?SERVICE=WFS&REQUEST=GetCapabilities) and [motorways](https://haleconnect.com/ows/services/org.789.30f487bd-4d22-4e3a-982a-f6a4d0eb51eb_wfs?SERVICE=WFS&REQUEST=GetCapabilities) | [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) | Datenquelle: [gip.gv.at](https://www.gip.gv.at) |

Both were fetched on 1 January 2027. ČÚZK and ÖVDAT have not checked or approved these files.

## Content

GeoJSON, longitude and latitude in ETRS89 (EPSG:4258), seven decimals. Each feature is one road link.

| Property | Meaning |
|---|---|
| `class` | 1 (most important) to 4 |
| `crossing` | 1 to 10, only for the ten links that end at a border crossing. The last point is the end at the border; the two countries' ends are up to 14 m apart |

Links that meet have exactly the same end point. Each file is one connected network: 347 links and 236 nodes in `auria.geojson`, 340 links and 248 nodes in `borea.geojson`.

## What was changed

1. Cut to the rectangle 15.3° to 16.9° east and 48.40° to 49.15° north: links with both ends inside, so a few lines reach slightly beyond it.
2. Classes joined. Czech: motorways 1, roads of class I, II and III 2, 3 and 4. Austrian: `mainRoad` and `firstClass` 1, `secondClass` 2, `thirdClass` 3, `fourthClass` 4; lower classes left out.
3. Roads that meet at the border matched by distance, and ten crossings chosen along its length.
4. Links joined where no other road branches off. Roundabouts, dual carriageways and links shorter than about 220 m reduced to one line or point. Short dead ends removed.
5. All connected roads of the classes 1 to 3 kept, and roads of class 4 added evenly until each country had about 340 links.
6. Lines simplified to 5 m. All names, numbers, identifiers and other attributes removed.
