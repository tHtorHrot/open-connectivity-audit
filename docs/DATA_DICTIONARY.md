# Data dictionary

| Field | Type | Required | Description |
|---|---|---:|---|
| client_uuid | UUID text | Yes | Stable device-generated record identifier |
| project_code | text | Yes | Short project identifier |
| project_name | text | Yes | Project display name |
| area_name | text | Yes | Survey area name |
| country | text | No | Country or territory |
| measured_at | ISO 8601 datetime | Yes | Original field measurement time |
| received_at | ISO 8601 datetime | Server | Time received by dashboard |
| device_name | text | No | Android device description |
| surveyor | text | Yes | Surveyor name or code |
| route_code | text | Yes | Route identifier such as `R01` |
| point_code | text | Yes | Point identifier such as `P03` |
| latitude | decimal | Yes | WGS 84 latitude |
| longitude | decimal | Yes | WGS 84 longitude |
| accuracy | decimal | Yes | Android-reported horizontal accuracy in metres |
| operator | text | Yes | Mobile network operator name |
| network_type | code | Yes | Canonical technology code |
| band | text | 4G/5G | Band or frequency label |
| ci | text | 4G/5G | Cell Identity or NR Cell Identity; text prevents overflow |
| pci | integer | 4G/5G | Physical Cell Identity |
| rsrp | decimal | 4G/5G | Reference Signal Received Power in dBm |
| rsrq | decimal | 4G/5G | Reference Signal Received Quality in dB |
| sinr | decimal | 4G/5G | SINR or SNR in dB, depending on handset output |

## Why CI is text

LTE CI and 5G NCI can exceed safe limits in some UI or spreadsheet workflows. Storing them as text preserves the exact identifier and leading zeros.

## No-service records

When `network_type` is `NO_SERVICE` or `EMERGENCY_ONLY`, the radio fields are stored as empty or null. This is intentional and distinguishes a valid blindspot observation from an incomplete 4G/5G record.
