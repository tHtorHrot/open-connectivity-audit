# Security policy

## Supported versions

Security fixes are provided for the latest released version.

## Reporting a vulnerability

Do not open a public issue for vulnerabilities that expose survey data, local network access, credentials, or signing material. Contact the repository maintainer privately through the email or security advisory channel configured on GitHub.

Include:

- affected version and component
- reproduction steps
- expected and actual behavior
- potential data exposure
- suggested mitigation, if known

## Deployment notes

The dashboard is designed for trusted local networks and field teams. It does not include user authentication or TLS termination by default. Do not expose the Flask/Waitress server directly to the public internet without adding authentication, HTTPS, access controls, rate limiting, and a production deployment review.

The Android application permits cleartext HTTP only to support synchronization over a local hotspot. Treat the survey Wi-Fi network as trusted.
