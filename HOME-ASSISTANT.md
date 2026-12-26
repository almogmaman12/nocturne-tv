# Home Assistant sensor status

Open **Home Assistant** in Nocturne Settings. The integration is optional and applies to the active local profile. It shows the last manually requested state of one `sensor` or `binary_sensor` entity while the result dialog is open.

1. In Home Assistant, choose a sensor and create a long-lived access token under your Home Assistant user. Prefer a separate non-admin account if your setup supports it. Treat the token as a credential with the privileges of its issuing account.
2. Use an HTTPS origin with a private IPv4 address, for example `https://192.168.1.50:8123`. The TLS certificate must chain to a trust anchor accepted by the Android app and include the IP address in its subject alternative name. The app validates both through Android’s default TLS implementation.
3. Enter the exact entity ID, such as `sensor.room_temperature`, and paste the access token into the masked input. Save, then choose **Refresh sensor status**. Saving creates the configuration. Refresh requests the entity and displays its state and optional unit.
4. Choose **Forget connection** to remove the locally saved configuration. Revoke the token in Home Assistant when it is no longer needed.

Only `GET /api/states/<entity_id>` is used. The configured origin has no path prefix. Connections go directly to that IP and refuse redirects. The app performs no discovery, polling, automation, service calls, or control actions. It keeps the credential in encrypted, app-private preferences using Android Keystore with associated data scoped to the profile and configured resource. Ordinary launcher exports and Recovery Center skip this store. The Setup dialog masks the token and disables capture and autofill on that screen.

If the sensor is unavailable, check whether the TV can reach the configured IP and port, whether Android accepts the certificate for the IP, and whether the token remains valid and grants access to that exact entity. Nocturne displays a generic connection error and leaves the configuration available for retry or replacement. Use the built-in sensor's normal history in Home Assistant for telemetry history.

The host fixtures verify address and entity restrictions, invalid credentials, and bounded response parsing against synthetic data. End-to-end verification requires a real Home Assistant HTTPS instance with an Android-trusted certificate and an authorized token.
