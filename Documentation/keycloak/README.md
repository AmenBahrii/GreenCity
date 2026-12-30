# Login, roles and cities (Keycloak)

Keycloak runs on `http://localhost:8180`. On its first start it imports `greencity-realm.json` from this folder.

## Roles

| Role | How the account is created | What it may do |
|---|---|---|
| `CITIZEN` | The person registers on the login page | Their own profile and complaints |
| `EMPLOYEE` | In the Keycloak console, with the email of their employee record | Their own tasks, attendance, leave and overtime; material for their tasks |
| `ADMIN` | In the Keycloak console, with a city | Everything municipal, **for their own city only** |

Names, emails, passwords and roles exist only in Keycloak. The services store just the user's Keycloak id (`sub`).

Every new account receives `CITIZEN` automatically. When an account holds several roles, only the strongest counts: `ADMIN`, then `EMPLOYEE`, then `CITIZEN`.

## Test accounts (development only)

| User | Password | Role | City |
|---|---|---|---|
| `citizen1` | `citizen123` | `CITIZEN` | chosen in the application |
| `employee1` | `employee123` | `EMPLOYEE` | |
| `admin1` | `admin123` | `ADMIN` | 1, Tunis |
| `admin2` | `admin123` | `ADMIN` | 2, Ariana |

## Create an administrator or an employee

1. Open `http://localhost:8180/admin`, sign in with `KEYCLOAK_ADMIN` / `KEYCLOAK_ADMIN_PASSWORD` from `Backend/.env`, and select the realm `greencity`.
2. **Users → Add user**: fill in username, email, first name and last name (all four are needed to log in).
3. For an administrator, set **City ID**: the id of the city in MS1 (`GET /api/v1/cities`). Without it, the account is refused everywhere a city matters.
4. **Credentials**: set a password. **Role mapping**: assign `ADMIN` or `EMPLOYEE`.

Only the Keycloak console can see or change **City ID**; people cannot choose it when they register.

## Where the token is checked

1. **Gateway:** signature, issuer, expiry, then whether the role may use that area at all.
2. **Each service, again:** the same token checks, so calling a service directly does not avoid them. Each service then checks the role and the city, and whose record it is: a citizen reaches only their own complaints, an employee only their own tasks, attendance, leave and overtime.

Answers: `401` without a valid token, `403` when the role or the city does not allow it. `/hello`, health, metrics and the API documentation stay public on each service.

The token always names `http://localhost:8180/realms/greencity` as issuer, because that is the address the browser uses. Inside Docker the services fetch the public keys from `http://keycloak:8080` instead (`KEYCLOAK_JWK_URI`).

## Get a token for Swagger, Postman or curl

PowerShell, from any folder:

```powershell
$token = (Invoke-RestMethod -Method Post http://localhost:8180/realms/greencity/protocol/openid-connect/token -Body @{ grant_type='password'; client_id='greencity-frontend'; username='admin1'; password='admin123' }).access_token
Invoke-RestMethod http://localhost:8080/api/v1/complaints -Headers @{ Authorization = "Bearer $token" }
```

In Swagger, click **Authorize** and paste the token. It lasts 5 minutes.

## After changing `greencity-realm.json`

Keycloak imports the file only when the realm does not exist. To load it again, delete the saved realm first. **This also deletes every account created since** (the four test accounts keep the same ids):

```bash
docker compose -f Backend/docker-compose.yml rm -sf keycloak
docker volume rm greencity_keycloak-data
docker compose -f Backend/docker-compose.yml up -d keycloak
```
