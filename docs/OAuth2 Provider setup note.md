### 🔐 OAuth2 Provider Setup
Currently, you can add an OAuth2 provider with one of the following types:

| type   | required fields                            |
|--------|--------------------------------------------|
| biruni | token-url, client-id, client-secret, scope |

To enable OAuth2 support, define the provider in `application.yml`:

```yaml
oauth2:
  providers:
    <provider-name>:   # Can be any value (e.g., smartup, google)
      type: biruni   # Currently only 'biruni' is supported
      token-url: http://localhost:8080/b6/security/oauth/token
      client-id: <your-client-id>
      client-secret: <your-client-secret>
      scope: read+write
```
- `<provider-name>`: Can be any string; it will be referenced by `bmb_endpoints.oauth2_provider`.
- `type`: Only `biruni` is supported for now.
- `token-url`: URL for generating and refreshing `access_token`.
- `client-id` and `client-secret`: OAuth2 credentials.
- `scope`: Authorization scope.

#### Example Configuration:
```yaml
oauth2:
  providers:
    smartup:
      type: biruni
      token-url: http://localhost:8080/b6/security/oauth/token
      client-id: 12344432421
      client-secret: ASLKDGHAJGF1341ASGHFAGFHj
      scope: read+write
    smartup-pharm:
      type: biruni
      token-url: http://localhost:9090/b6/security/oauth/token
      client-id: 2543
      client-secret: HEHUIOHEOIH13AEIFHJ
      scope: read
```
**Note:** The `bmb_endpoints.oauth2_provider` value must match one of the provider names listed in `application.yml`.

After defining the properties, restart the application. You can check available OAuth2 providers by sending a GET request to:
```
http://biruni-message-broker-uri/artemis/api/v1/oauth2-provider/info
```