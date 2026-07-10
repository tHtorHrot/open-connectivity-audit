# Privacy and responsible use

## Data minimization

The standard form does not require a phone number, subscriber identifier, SIM serial number, IMEI, name of residents, address of individuals, or photographs of people.

Do not extend the form with personal data unless there is a clear legal basis, informed consent, and a documented retention policy.

## Local-first model

- field records are stored in the Android application's local SQLite database
- synchronization sends records only to the dashboard address selected by the user
- the default project does not use an external cloud service
- exported files are controlled by the operator of the device

## Device and backup responsibility

Protect survey phones and laptops with screen locks. Create daily backups. Remove data securely when the project retention period ends.

## Public repositories

Never commit:

- real field databases
- exported participant or surveyor personal data
- `.env` files
- Android signing keys
- passwords or access tokens
- `local.properties`

The repository `.gitignore` excludes common sensitive runtime files, but maintainers must still review every commit.
