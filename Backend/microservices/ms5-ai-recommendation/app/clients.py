"""Calls to MS2 and MS3, found through Eureka, with the administrator's own token."""
import logging

import httpx
import py_eureka_client.eureka_client as eureka_client

TIMEOUT_SECONDS = 3

log = logging.getLogger("uvicorn.error")


class ServiceDown(Exception):
    pass


async def get_json(service: str, path: str, token: str, params: dict | None = None):
    async def call(url: str):
        async with httpx.AsyncClient(timeout=TIMEOUT_SECONDS) as http:
            response = await http.get(url, params=params, headers={"Authorization": f"Bearer {token}"})
            response.raise_for_status()
            return response.json()

    try:
        return await eureka_client.walk_nodes_async(service, path, walker=call)
    except Exception as error:  # Eureka, network, HTTP status or invalid JSON: no usable answer either way
        log.warning("%s is not answering: %r", service, error)
        raise ServiceDown(f"{service} is not answering: {error}") from error


async def available_employees(city_id: int, day: str, token: str) -> list[dict]:
    return await get_json("ms2-human-resources", "/api/v1/employees/availability", token,
                          {"cityId": city_id, "date": day})


async def workload(token: str) -> dict[int, dict]:
    rows = await get_json("ms3-field-operations", "/api/v1/tasks/workload", token)
    return {row["employeeId"]: row for row in rows}
