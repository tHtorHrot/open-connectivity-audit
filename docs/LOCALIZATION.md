# Localization

The generic v1.0.0 user interface is written in English so the same package can be used across countries. Survey content such as project names, area names, country, operator, route, and point codes is entered at runtime and can use local languages and scripts.

## Android

Static text is stored partly in `android-app/app/src/main/res/values/strings.xml` and partly in layouts or Java messages. Contributors can move additional text into Android string resources and add locale directories such as:

```text
values-in/strings.xml
values-fr/strings.xml
values-es/strings.xml
```

Keep API codes, database columns, and network technology codes unchanged.

## Dashboard

Dashboard labels are in:

```text
dashboard/templates/index.html
dashboard/static/app.js
```

A future contribution may add runtime language packs. Do not translate API field names or canonical network codes.
