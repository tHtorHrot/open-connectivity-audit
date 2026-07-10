# Dashboard guide

## Classic layout

The dashboard keeps the classic two-column layout:

- left panel for manual entry, project settings, GeoJSON, and exports
- right panel for the map, filters, summary cards, and recent records

## Configuration

The dashboard configuration is stored in `dashboard/config/settings.json` and can be edited from the interface.

Important settings:

| Setting | Purpose |
|---|---|
| Dashboard title | Local project or organization branding |
| Default project code | Stable short identifier such as `ISLAND-01` |
| Default project name | Human-readable project name |
| Default area | Village, district, island, municipality, or study area |
| Country | Optional country label |
| Default latitude/longitude | Initial map centre |
| Default zoom | Initial map scale |
| Online basemap | Enable or disable web map tiles |
| Tile URL | Replace OSM with a compatible XYZ tile service |

## Multiple projects

One dashboard can store multiple projects. Every Android record includes project metadata. Use the project filter to isolate a survey. Boundaries are stored separately per project code.

Keep project codes stable. Changing the display name is safe, but reusing the same code for unrelated projects can mix records.

## GeoJSON boundaries

Upload a Polygon, MultiPolygon, Feature, or FeatureCollection. The file is associated with the selected project code. The boundary is a map aid and does not have to be an official legal boundary, but its provenance should be documented.

## Map behaviour

The dashboard uses a lightweight built-in web map renderer and XYZ tiles. The basemap can be disabled. Survey points and GeoJSON boundaries remain visible without internet after the dashboard is loaded locally.

## Backups

- **CSV export** provides tabular data for QGIS, spreadsheets, or statistical analysis.
- **SQLite backup** copies the complete database.
- **Complete backup ZIP** includes the database, configuration, and GeoJSON boundaries.

Create a backup at the end of each field day and before upgrading the software.
