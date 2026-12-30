"""Checks the Keycloak token on every business endpoint, even when the call did not pass the gateway."""
import os
from dataclasses import dataclass
from typing import Annotated, Optional

import jwt
from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

ISSUER = os.getenv("KEYCLOAK_ISSUER", "http://localhost:8180/realms/greencity")
JWK_URI = os.getenv("KEYCLOAK_JWK_URI", f"{ISSUER}/protocol/openid-connect/certs")

# Strongest first: Keycloak gives every new account CITIZEN, so staff accounts can hold two roles
ROLES = ("ADMIN", "EMPLOYEE", "CITIZEN")

keys = jwt.PyJWKClient(JWK_URI, timeout=5)
bearer = HTTPBearer(auto_error=False, description="Access token issued by Keycloak")


@dataclass(frozen=True)
class User:
    id: str
    role: Optional[str]
    city_id: Optional[int]


def current_user(credentials: Annotated[Optional[HTTPAuthorizationCredentials], Depends(bearer)]) -> User:
    unauthorized = HTTPException(
        status.HTTP_401_UNAUTHORIZED,
        "A valid access token is required",
        headers={"WWW-Authenticate": "Bearer"},
    )
    if credentials is None:
        raise unauthorized
    try:
        claims = jwt.decode(
            credentials.credentials,
            keys.get_signing_key_from_jwt(credentials.credentials).key,
            algorithms=["RS256"],
            issuer=ISSUER,
            leeway=30,
            options={"require": ["exp", "iss", "sub"], "verify_aud": False},
        )
    except jwt.PyJWKClientConnectionError as error:
        raise HTTPException(status.HTTP_503_SERVICE_UNAVAILABLE, "Keycloak is unreachable") from error
    except jwt.PyJWTError as error:
        raise unauthorized from error

    granted = claims.get("realm_access", {}).get("roles", [])
    role = next((name for name in ROLES if name in granted), None)
    return User(id=claims["sub"], role=role, city_id=claims.get("city_id"))


def require_admin(user: Annotated[User, Depends(current_user)]) -> User:
    if user.role != "ADMIN":
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Access denied: requires role ADMIN")
    return user


def require_own_city(user: User, city_id: int) -> None:
    """An administrator only works on their own city."""
    if user.city_id != city_id:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Access denied: this belongs to another city")


def own_city(user: User) -> int:
    if user.city_id is None:
        raise HTTPException(status.HTTP_403_FORBIDDEN, "Access denied: no city is assigned to this account")
    return user.city_id


def raw_token(credentials: Annotated[HTTPAuthorizationCredentials, Depends(bearer)]) -> str:
    """Passed on to MS2 and MS3, which check it again. Use it only next to Admin, which validates it."""
    return credentials.credentials if credentials else ""


Admin = Annotated[User, Depends(require_admin)]
Token = Annotated[str, Depends(raw_token)]
