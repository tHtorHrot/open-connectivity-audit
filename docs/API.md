# API V3 reference

Base URL example:

```text
http://192.168.137.1:5000
```

All API responses use JSON. API V3 is retained for compatibility with the Android application derived from the original survey system.

## Health check

```http
GET /api/v3/health
```

Example response:

```json
{
  "ok": true,
  "product": "open-connectivity-audit",
  "api_version": 3,
  "version": "1.0.0"
}
```

## Synchronize measurements

```http
POST /api/v3/sync
Content-Type: application/json
```

```json
{
  "api_version": 3,
  "measurements": [
    {
      "client_uuid": "550e8400-e29b-41d4-a716-446655440000",
      "project_code": "EXAMPLE",
      "project_name": "Example Connectivity Survey",
      "area_name": "Example District",
      "country": "Example Country",
      "measured_at": "2026-07-10T09:30:00+07:00",
      "device_name": "Android device",
      "surveyor": "Surveyor 1",
      "route_code": "R01",
      "point_code": "P01",
      "latitude": -6.2001,
      "longitude": 106.8001,
      "accuracy": 7.5,
      "operator": "Example Mobile",
      "network_type": "4G_LTE",
      "band": "B3 - 1800 MHz",
      "ci": "231004990",
      "pci": 442,
      "rsrp": -99,
      "rsrq": -12,
      "sinr": 5
    }
  ]
}
```

Per-record statuses:

- `accepted`: new UUID inserted
- `duplicate`: same UUID and same content already present
- `updated`: same UUID exists but content changed
- `error`: validation failed

## List points

```http
GET /api/v3/points
```

Optional filters:

```text
project, operator, route, surveyor, network, q
```

## Summary

```http
GET /api/v3/summary
```

Uses the same filters as `/api/v3/points`.

## Options

```http
GET /api/v3/options
```

Returns distinct project, operator, route, surveyor, and network values.

## Configuration

```http
GET /api/v3/config
PUT /api/v3/config
```

## Boundary

```http
GET    /api/v3/boundary?project=EXAMPLE
POST   /api/v3/boundary
DELETE /api/v3/boundary?project=EXAMPLE
```

For upload, submit multipart form data containing `project` and `file`.

## Manual entry

```http
POST /api/v3/manual
```

The dashboard may omit `client_uuid`; the server generates one.

## Network codes

```text
NO_SERVICE
EMERGENCY_ONLY
2G
3G
4G_LTE
4G_LTE_A
5G_NSA
5G_SA
UNKNOWN
```
