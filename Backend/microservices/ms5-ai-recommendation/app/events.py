"""Listens to MS3: who was finally assigned, and how the task ended."""
import asyncio
import json
import logging
import os

import aio_pika

from app.store import Store

URL = os.getenv("RABBITMQ_URL", "amqp://greencity:greencity@localhost:5672/")
EXCHANGE, DEAD_LETTER_EXCHANGE = "greencity.events", "greencity.events.dlx"
QUEUE = "ms5.events"
ATTEMPTS = 3

log = logging.getLogger("uvicorn.error")


def rank_of(recommendation: dict, employee_id: int) -> int | None:
    return next((c["rank"] for c in recommendation["candidates"] if c["employeeId"] == employee_id), None)


async def handle(event: dict, store: Store) -> None:
    """Handling the same event twice writes the same values, so repeated deliveries do no harm."""
    task = event["payload"]
    if task.get("complaintId") is None:
        return  # Planned by the city itself, without a complaint
    recommendation = await store.latest_recommendation(task["complaintId"])
    if recommendation is None:
        return  # Assigned without a recommendation, while MS5 was down
    if event["eventType"] == "TaskAssigned":
        await store.save_feedback(recommendation["_id"], {
            "selectedEmployeeId": task["employeeId"],
            "recommendedRank": rank_of(recommendation, task["employeeId"]),
            "administratorId": task["changedBy"],
        })
    elif event["eventType"] == "TaskCompleted":
        await store.save_feedback(recommendation["_id"], {
            "taskOutcome": "COMPLETED_ON_TIME" if task["onTime"] else "COMPLETED_LATE",
        })
    elif event["eventType"] == "TaskCancelled":
        await store.save_feedback(recommendation["_id"], {"taskOutcome": "CANCELLED"})


async def listen(store: Store) -> None:
    """Runs until cancelled; a RabbitMQ that is not there yet is tried again."""
    while True:
        try:
            connection = await aio_pika.connect_robust(URL)
            break
        except (OSError, aio_pika.exceptions.AMQPError) as error:
            log.warning("RabbitMQ is unreachable, trying again: %s", error)
            await asyncio.sleep(5)
    async with connection:
        channel = await connection.channel()
        await channel.set_qos(prefetch_count=1)
        exchange = await channel.declare_exchange(EXCHANGE, aio_pika.ExchangeType.TOPIC, durable=True)
        dead_letters = await channel.declare_exchange(DEAD_LETTER_EXCHANGE, aio_pika.ExchangeType.DIRECT, durable=True)
        await (await channel.declare_queue(f"{QUEUE}.dlq", durable=True)).bind(dead_letters, QUEUE)
        queue = await channel.declare_queue(QUEUE, durable=True, arguments={
            "x-dead-letter-exchange": DEAD_LETTER_EXCHANGE, "x-dead-letter-routing-key": QUEUE})
        for key in ("task.assigned", "task.completed", "task.cancelled"):
            await queue.bind(exchange, key)
        await queue.consume(lambda message: receive(message, store))
        await asyncio.Future()


async def receive(message: aio_pika.abc.AbstractIncomingMessage, store: Store) -> None:
    async with message.process(requeue=False):  # An error rejects the message, which moves it to the .dlq queue
        for attempt in range(1, ATTEMPTS + 1):
            try:
                await handle(json.loads(message.body), store)
                return
            except Exception:
                log.exception("Event could not be handled (attempt %s of %s)", attempt, ATTEMPTS)
                if attempt == ATTEMPTS:
                    raise
                await asyncio.sleep(attempt)
