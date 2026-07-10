# GeoJSON boundary guide

A boundary is optional. It helps focus the map, divide routes, and check whether points fall inside the intended survey area.

## Accepted structures

- `FeatureCollection`
- `Feature`
- `Polygon`
- `MultiPolygon`

Use WGS 84 longitude/latitude coordinates, commonly represented as EPSG:4326.

## Sources

Possible sources include:

- national or local government geospatial portals
- municipal GIS offices
- OpenStreetMap-derived administrative data, where licensing and accuracy are appropriate
- manual digitization in QGIS or geojson.io
- a locally validated working boundary

Always record the source, date, status, and validation method. A manually digitized working boundary should not be described as a legally definitive boundary.

## Create in QGIS

1. Add a basemap.
2. Create a new polygon layer with CRS EPSG:4326.
3. Digitize the survey boundary.
4. Add attributes such as `name`, `source`, `status`, and `validated_by`.
5. Export as GeoJSON.

## Minimal example

See `sample-data/example-boundary.geojson`.
