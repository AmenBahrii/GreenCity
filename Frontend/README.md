# GreenCity Frontend (Angular 19+)

Single-page client portal connecting exclusively to **API Gateway (`:8080`)** with **Keycloak (`:8180`)** OIDC PKCE authentication.

- **Modules mapped to backend services:** Complaints (`MS1`), HR (`MS2`), Field Ops (`MS3`), Resources (`MS4`), AI Dispatch (`MS5`).
- **Docker:** `nginx.conf` proxies `/api/` to `http://api-gateway:8080/api/`.
