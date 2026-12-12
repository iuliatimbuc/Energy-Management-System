"""
Simulator pentru MAI MULTE device-uri deodata (Tema 3 - testarea load balancing-ului).
Trimite cate o masuratoare pentru fiecare device la fiecare pas, in acelasi data.exchange
(routing key device.<id>.measurement). Load balancer-ul le imparte intre replicile monitoring.

Exemple:
  python multi_simulator.py --devices 10,11 --interval 1
  python multi_simulator.py --devices 1-20 --interval 1 --date 2026-12-21
  python multi_simulator.py --devices 1-10000 --interval 0      (test de incarcare: 10000 de senzori)
"""
import argparse
import json
import random
import time
from datetime import datetime

import pika

from simulator import STEP, generate_value


def parse_devices(spec: str) -> list[int]:
    ids = []
    for part in spec.split(","):
        part = part.strip()
        if "-" in part:
            a, b = part.split("-")
            ids.extend(range(int(a), int(b) + 1))
        elif part:
            ids.append(int(part))
    return ids


def main():
    with open("config.json", encoding="utf-8") as f:
        cfg = json.load(f)

    parser = argparse.ArgumentParser(description="Multi smart meter simulator")
    parser.add_argument("--devices", default=str(cfg["device_id"]), help="ex: 10,11 sau 1-20")
    parser.add_argument("--interval", type=float, default=cfg["interval_seconds"],
                        help="secunde reale intre doi pasi (un pas = 10 minute simulate)")
    parser.add_argument("--date", default=cfg.get("start_date"), help="ziua simulata (yyyy-mm-dd)")
    args = parser.parse_args()

    devices = parse_devices(args.devices)
    rmq = cfg["rabbitmq"]
    credentials = pika.PlainCredentials(rmq["username"], rmq["password"])
    connection = pika.BlockingConnection(
        pika.ConnectionParameters(host=rmq["host"], port=rmq["port"], credentials=credentials))
    channel = connection.channel()
    channel.exchange_declare(exchange=rmq["exchange"], exchange_type="topic", durable=True)

    day = datetime.strptime(args.date, "%Y-%m-%d") if args.date else datetime.now()
    moment = day.replace(hour=0, minute=0, second=0, microsecond=0)
    bases = {d: random.uniform(0.05, 0.15) for d in devices}   # fiecare device are consumul lui de baza

    print(f"Simulator pornit pentru {len(devices)} device-uri. Ctrl+C pentru oprire.")
    try:
        while True:
            for device_id in devices:
                message = {
                    "timestamp": int(moment.timestamp() * 1000),
                    "device_id": device_id,
                    "measurement_value": generate_value(bases[device_id], moment),
                }
                channel.basic_publish(
                    exchange=rmq["exchange"],
                    routing_key=f"device.{device_id}.measurement",
                    body=json.dumps(message),
                    properties=pika.BasicProperties(content_type="application/json", delivery_mode=2),
                )
            print(f"[{moment:%Y-%m-%d %H:%M}] sent {len(devices)} measurements")
            moment += STEP
            time.sleep(args.interval)
    except KeyboardInterrupt:
        print("Simulator oprit.")
    finally:
        connection.close()


if __name__ == "__main__":
    main()