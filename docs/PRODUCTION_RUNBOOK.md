# Private beta deployment runbook

This is a preparation runbook. External deployment has not been approved. The owner's budget is strictly $0: no hosting, domain, credit, subscription, paid trial or billable resource may be purchased or created. The existing local machine is the only validated no-new-charge full-stack host. No production account, realm or data exists. Use `deploy/compose.beta.yaml` after the security gates in [readiness report](PRODUCTION_READINESS.md) pass.

## Before provision

1. Decide whether the existing local machine can stay powered and networked, who may use the beta, how they may reach it without creating a paid resource, and where encrypted backup copies can live outside the active Docker store at $0. Agree retention, privacy and invitation policy. Record licensed data sources independently. Do not create a cloud account or a billable resource under this budget.
2. For a future **already owned** Ubuntu LTS machine only, install current security updates and Docker Engine/Compose from the official packages. The four-service rehearsal used approximately 1 GiB RAM at idle and brief load inside a 6 GiB VM. A 4 GiB host is a hypothesis requiring a separate complete-stack and backup load test; 8 GiB offers more operating margin but is not a purchase recommendation. Restrict SSH to named administrator keys and preferably an administrator VPN or fixed IP. Disable password SSH and root login. Keep Docker daemon socket, PostgreSQL and Keycloak container ports off the public network. Set system time synchronization. Docker-published ports can bypass UFW rules; inspect actual iptables/nftables exposure and use a host firewall policy tested from outside before enabling public binding.
3. Keep `BIND_ADDRESS=127.0.0.1` for local work. Public binding is a separate approved step requiring a verified secure access route and HTTPS names; do not assume free DNS or a purchased domain. Prepare `deploy/private.env` outside Git with mode 0600, unique random database and Keycloak passwords, a confidential OIDC client secret and exact domain names. Do not copy the local realm, demo account or development password. `private.env.example` is a field list and contains no usable credential.
4. Pin and review container digests before release. Set image update cadence. Configure Caddy automatic TLS and renewal. Do not open the beta until both certificates and HSTS behavior pass. The first local test with non-public names needs a local CA and explicit trust. Never disable TLS checks for the real beta.

## First initialization

Run `docker compose --env-file deploy/private.env -f deploy/compose.beta.yaml config` and review resolved service names without printing secrets to logs or tickets. Run `docker compose --env-file deploy/private.env -f deploy/compose.beta.yaml up -d db`. The init script creates a separate Keycloak database only on a new PostgreSQL volume. For an existing volume, create and validate the database through a controlled migration. Never rerun initialization blindly.

Bootstrap Keycloak through a temporary administrator identity using the documented Keycloak procedure. Create the `careerradar` realm, configure a confidential OIDC authorization-code client with PKCE, exact redirect `https://APP_DOMAIN/login/oauth2/code/career`, web origins and logout redirect. Use the bundled CareerRadar login theme, enable internationalization, set Turkish as the supported and default locale, and verify the actual login page labels. The restored rehearsal realm still showed English labels and cannot serve as proof of Turkish configuration. Disable public user registration, self-service password reset and sample users. Issue synthetic invitation-only beta accounts using the agreed policy. Remove temporary administrator bootstrap secrets after setup. Restrict administrative access to SSH tunnel or a private management route. The public reverse proxy rejects `/admin` paths.

Start Keycloak and validate its realm issuer and TLS chain. Start the app only after the issuer is ready. Run `docker compose ... up -d app proxy`. Keep Jooble, Jobicy automation and synthetic scheduler disabled. There is no production configuration to publish Jobicy data. Separate provider permission and request budget approval is required.

## Release checks

- Confirm `https://APP_DOMAIN/actuator/health/readiness` returns healthy and liveness responds. Keep detailed health output unavailable to anonymous users.
- Validate the Flyway history and checksums using an isolated copy of the database before applying an update. Back up first. A changed applied migration fails the deployment.
- Confirm `/jobs` contains zero demo catalog records and no real records until an authorized source is separately enabled. Public source directory status must still describe manual-only sources accurately.
- Test HTTPS redirect, Secure and HttpOnly session cookie, CSRF rejection, anonymous denial on `/api/v1/me/**`, real OIDC login and logout using invitation-only synthetic beta accounts. Test account A cannot view B's profile, tracked applications or reminders.
- Check structured JSON logs without bearer tokens, session cookies, personal notes or profile data. Monitor availability, database connections, Java heap, disk, TLS expiry, failed migrations, backup age and scheduler runs.

## Backup and restore

Use `deploy/backup.sh` only with an encrypted destination outside the active Docker data store. It creates globals plus custom-format dumps for the app and identity databases and a SHA-256 manifest. It does not upload or encrypt by itself. A daily local job may be prepared, but do not activate it until the $0 destination, encryption, free capacity, retention, automatic failure alert and full restore test are approved. A second copy on the same external SSD is not an off-host backup. Do not assume a paid backup service or VM snapshot.

Restore rehearsal on a disposable isolated PostgreSQL instance. Check checksums, create roles from globals, restore Keycloak and CareerRadar databases with `pg_restore --clean --if-exists --no-owner`, run the application against restored data with live ingestion disabled, verify account IDs, profile rows, application counts, reminders and Flyway version. Log in with an isolated test identity, verify logout and restart behavior, then destroy the rehearsal copy. Never restore over a live beta database without an incident approval and a fresh backup. Record recovery time and last recoverable timestamp.

## Restart and incidents

The application currently uses in-memory servlet sessions. Restarting the app ends active sessions. Users must sign in again. Persistent application accounts, profiles and reminder records live in PostgreSQL and survive a restart. Do not claim uninterrupted login until persistent sessions or a measured maintenance policy is approved. Keycloak sessions and application sessions have different lifetimes. Test forced restart and idle timeout during the rehearsal.

PostgreSQL lease fencing and source state persist across restarts. The local Jobicy scheduler remains disabled in the beta configuration. To approve future automation, validate the source contract, rate budget, endpoint behavior, duplicate prevention, recovery after expiry and monitoring alerts in a separate change.

For a failed release, stop app traffic, preserve logs without secrets, restore the preceding image digest and database backup if schema compatibility requires it. Flyway migrations are forward-only. Do not edit an applied migration or assume an old binary can read a newer schema. Record the incident and notify affected beta users under the agreed privacy process.
