# GreenCity Frontend (Angular 19+)

Single-page client portal connecting exclusively to **API Gateway (`:8080`)** with **Keycloak (`:8180`)** OIDC PKCE authentication.

- **Modules mapped to backend services:** Complaints (`MS1`), HR (`MS2`), Field Ops (`MS3`), Resources (`MS4`), AI Dispatch (`MS5`).
- **Login:** Keycloak page (`core/auth`); each role sees only its own menu (`areas` in `app.routes.ts`). Test accounts: [Documentation/keycloak](../Documentation/keycloak/README.md).
- **Development:** `npm install`, then `npm start`. `/api` is forwarded to the gateway on `GATEWAY_PORT` from `Backend/.env` (`proxy.conf.mjs`).
- **Docker:** `nginx.conf` proxies `/api/` to `http://api-gateway:8080/api/`.
