# Migration from Benteng-specific V3

The generic project keeps API version 3 and the core measurement schema, but adds project metadata and uses generic paths and branding.

## Dashboard database migration

Use:

```bash
python tools/migrate_benteng_v3.py \
  --source path/to/audit_benteng_v3.db \
  --target dashboard/data/connectivity_audit.db \
  --project-code BENTENG \
  --project-name "Benteng Connectivity Audit" \
  --area-name "Kelurahan Benteng" \
  --country Indonesia
```

The script copies rows, preserves `client_uuid`, and safely skips exact duplicates. Back up both databases first.

## Android application

The generic Android application has a different application ID, so it can coexist with the former Benteng application. Local Android data is not automatically migrated between applications.

Recommended process:

1. Synchronize all pending records from the old application to the old dashboard.
2. Migrate the dashboard database.
3. Install and configure the new application.
4. Keep the old application until the migration is verified.

## Boundaries

Copy or re-upload the former GeoJSON boundary using the new project code. Boundaries are stored in:

```text
dashboard/data/boundaries/<project-code>.geojson
```
