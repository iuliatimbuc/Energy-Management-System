"""
Device Data Simulator (Producer)
Genereaza masuratori de consum la fiecare 10 minute (simulate) pentru un device
si le PUBLICA in RabbitMQ, in exchange-ul 'data.exchange' (topic),
cu routing key 'device.<id>.measurement'.

Rulare:  python simulator.py --device-id 3 --interval 1 --date 2026-11-19
"""
import argparse
import json
import random
import time
from datetime import datetime, timedelta

import pika

STEP = timedelta(minutes=10)   # fiecare masuratoare = consumul pe 10 minute


def hour_factor(hour: int) -> float:
    """Tiparul zilnic: putin noaptea, mai mult dimineata, maxim seara."""
    if 0 <= hour < 6:
        return 0.4    # noaptea
    if 6 <= hour < 9:
        return 0.9    # dimineata
    if 9 <= hour < 17:
        return 0.7    # in timpul zilei
    if 17 <= hour < 22:
        return 1.5    # seara (varf de consum)
    return 0.8        # 22-24


def generate_value(base: float, moment: datetime) -> float:
    """Consumul (kWh) pe 10 minute: baza * factorul orei * o mica fluctuatie (+/-15%)."""
    noise = random.uniform(0.85, 1.15)
    return round(base * hour_factor(moment.hour) * noise, 4)


def main():
    with open("config.json", encoding="utf-8") as f:
        cfg = json.load(f)

    parser = argparse.ArgumentParser(description="Smart meter simulator")
    parser.add_argument("--device-id", type=int, default=cfg["device_id"])
    parser.add_argument("--interval", type=float, default=cfg["interval_seconds"],
                        help="secunde reale intre doua mesaje")
    parser.add_argument("--date", default=cfg.get("start_date"),
                        help="ziua simulata (yyyy-mm-dd), implicit azi")
    args = parser.parse_args()

    rmq = cfg["rabbitmq"]
    exchange = rmq["exchange"]
    routing_key = f"device.{args.device_id}.measurement"

    # conexiunea la RabbitMQ (portul 5672 expus de containerul rabbitmq)
    credentials = pika.PlainCredentials(rmq["username"], rmq["password"])
    connection = pika.BlockingConnection(
        pika.ConnectionParameters(host=rmq["host"], port=rmq["port"], credentials=credentials))
    channel = connection.channel()
    # declaram exchange-ul (idempotent: daca exista deja, nu se schimba nimic)
    channel.exchange_declare(exchange=exchange, exchange_type="topic", durable=True)

    # ceasul simulat porneste la 00:00 in ziua aleasa
    day = datetime.strptime(args.date, "%Y-%m-%d") if args.date else datetime.now()
    moment = day.replace(hour=0, minute=0, second=0, microsecond=0)
    base = random.uniform(0.05, 0.15)   # sarcina de baza (kWh / 10 min), aleasa la pornire

    print(f"Simulator pornit: device {args.device_id}, exchange '{exchange}', "
          f"routing key '{routing_key}', baza {base:.3f} kWh/10min. Ctrl+C pentru oprire.")
    try:
        while True:
            message = {
                "timestamp": int(moment.timestamp() * 1000),   # ora locala -> milisecunde
                "device_id": args.device_id,
                "measurement_value": generate_value(base, moment),
            }
            channel.basic_publish(
                exchange=exchange,
                routing_key=routing_key,
                body=json.dumps(message),
                properties=pika.BasicProperties(content_type="application/json", delivery_mode=2),
            )
            print(f"[{moment:%Y-%m-%d %H:%M}] sent {message}")
            moment += STEP
            time.sleep(args.interval)
    except KeyboardInterrupt:
        print("Simulator oprit.")
    finally:
        connection.close()


if __name__ == "__main__":
    main()