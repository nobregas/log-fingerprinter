import json
import uuid
import pika
import time
import random
import os
from faker import Faker

fake = Faker()

RABBIT_HOST = os.getenv('RABBITMQ_HOST', 'localhost')
RABBIT_USER = os.getenv('RABBITMQ_DEFAULT_USER', 'guest')
RABBIT_PASS = os.getenv('RABBITMQ_DEFAULT_PASS', 'guest')
QUEUE_NAME = os.getenv('QUEUE_NAME', 'logs_queue')
INTERVAL = float(os.getenv('INJECTION_INTERVAL', '0.2'))

credentials = pika.PlainCredentials(RABBIT_USER, RABBIT_PASS)

print(f"Connecting to {RABBIT_HOST} on queue {QUEUE_NAME} ...")

while True:
    try:
        connection = pika.BlockingConnection(
            pika.ConnectionParameters(host=RABBIT_HOST, credentials=credentials)
        )
        channel = connection.channel()
        channel.queue_declare(queue=QUEUE_NAME, durable=True)
        break

    except pika.exceptions.AMQPConnectionError:
        print("Awaiting RabbitMQ...")
        time.sleep(5)

print("Starting Logs injection")
    
def generate_complex_log():
    log_entry = {
        "timestamp": fake.iso8601(),
        "level": random.choice(["INFO", "WARN", "ERROR", "DEBUG"]),
        "service": random.choice(["auth-service", "billing-api", "transcoder-worker", "recommender-engine"]),
        "trace_id": str(uuid.uuid4()),
        "span_id": str(uuid.uuid4())[:8],
        "client_ip": fake.ipv4(),
        "latency_ms": random.randint(5, 2000),
        "user_context": {
            "uid": random.randint(100000, 999999),
            "region": random.choice(["US-EAST-1", "SA-EAST-1", "EU-WEST-2"]),
            "plan": random.choice(["basic", "standard", "premium_4k"]),
            "session_flags": [random.randint(0,10) for _ in range(5)]
        },
        "payload": {
            "action": "buffer_start",
            "movie_id": random.randint(5000, 10000),
            "bitrate_kbps": random.randint(1000, 15000),
            "cdn_node": f"cdn-{random.randint(1,50)}.nflxvideo.net",
            "error_msg": fake.sentence(nb_words=10) if random.random() < 0.2 else None 
        }
    }
    return json.dumps(log_entry)

start_time = time.time()
duration = 60

try:
    while (time.time() - start_time) < duration:
        log_message = generate_complex_log()
        channel.basic_publish(
                exchange='',
                routing_key=QUEUE_NAME,
                body=log_message,
                properties=pika.BasicProperties(
                    delivery_mode=2,
                    content_type='text/plain',
                    content_encoding='utf-8',
                    priority=0
                )
            )
        time.sleep(INTERVAL)

except KeyboardInterrupt:
    connection.close()
    print("Injection stopped.")
