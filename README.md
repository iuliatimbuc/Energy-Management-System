# Energy Management System

A microservices platform for monitoring the energy consumption of smart devices. It collects smart meter
measurements through a message broker, aggregates them per hour, and alerts the device owner in real time
when consumption goes over the limit.

Built for the Distributed Systems course at the Technical University of Cluj-Napoca (2026–2027).

**Stack:** Java 17 · Spring Boot 3.5 · Spring Cloud Gateway · RabbitMQ · WebSocket/STOMP · PostgreSQL 16 ·
React 18 · Docker Compose & Swarm · GitLab CI/CD · Python

## Features

**Administrators** can:
- create, edit and delete users and devices, and assign devices to users
- chat live with clients

**Clients** can:
- see their devices and an hourly consumption chart for any day
- get an instant alert when a device exceeds its maximum hourly consumption
- ask a support chatbot (13 keyword rules in English and Romanian, with Google Gemini as fallback) or talk to
  an administrator

## Architecture

![Deployment diagram](docs/deployment-diagram3.drawio.png)

| Service | Role | Port | Exposed on host |
|---|---|---|---|
| `frontend` | React app served by nginx, which proxies `/api` and `/ws` to the gateway | 80 | 3000 |
| `gateway` | Single entry point: routing, JWT validation, role checks | 8080 | 8080 |
| `auth-service` | Login, registration, JWT issuing | 8083 | – |
| `user-service` | User management | 8081 | – |
| `device-service` | Device management and assignment | 8082 | – |
| `monitoring-service` (2 replicas) | Hourly aggregation, overconsumption alerts | 8084 | – |
| `load-balancer` | Distributes measurements between monitoring replicas | 8085 | 8085 |
| `chat-service` | Rule-based and AI support, admin chat | 8086 | – |
| `websocket-service` | Pushes alerts and chat messages to the browser | 8087 | – |
| `rabbitmq` | Message broker and management UI | 5672 / 15672 | 5672 / 15672 |

Auth, user, device and monitoring each own a separate PostgreSQL database. All monitoring replicas share one.

### How a measurement becomes an alert

```
simulator ──▶ data.exchange ──▶ load-balancer ──▶ monitoring.ingest.<N> ──▶ monitoring replica N
                                                                                  │
browser ◀──STOMP── websocket-service ◀── notification.exchange ◀── limit exceeded ┘
```

### Design decisions

- **Consistent hashing instead of round robin.** Hourly consumption is accumulated in one database row per
  device and hour, so two replicas handling the same device could overwrite each other. Hashing on the device
  id keeps each device on one replica. With 10,000 devices the split is about 51% / 49%, and going from 2 to 3
  replicas moves only the ~3,000 devices that belong to the new replica.
- **Automatic replica discovery.** Every 5 seconds the load balancer asks RabbitMQ which ingest queues have
  consumers and rebuilds the hash ring if the list changed.
- **Event-driven synchronization.** Services keep local copies of the data they need, updated through events.
- **Private WebSocket channels.** The JWT is checked on connect and every subscription is authorized, so
  clients receive only their own alerts and messages.

<details>
<summary>RabbitMQ exchanges and queues</summary>

| Exchange | Queue | Binding | Producer | Consumer |
|---|---|---|---|---|
| `sync.exchange` | `sync.auth-service` | `user.*` | user-service | auth-service |
| `sync.exchange` | `sync.device-service` | `user.*` | user-service | device-service |
| `sync.exchange` | `sync.monitoring` | `device.*` | device-service | monitoring replicas |
| `data.exchange` | `device.data.collection` | `device.*.measurement` | simulator | load-balancer |
| *(default)* | `monitoring.ingest.<N>` | – | load-balancer | monitoring replica N |
| `notification.exchange` | `websocket.notifications` | `notification.*` | monitoring replicas | websocket-service |
| `chat.exchange` | `websocket.chat` | `chat.*` | chat-service | websocket-service |

</details>

## Getting started

You need Docker Desktop, and Python 3 for the simulator.

1. *(Optional)* To enable AI answers, create a `.env` file in the project root with a
   [Gemini API key](https://aistudio.google.com/apikey). Without it, the chatbot uses only its rules.
   ```
   GEMINI_API_KEY=your_key
   ```
2. Start everything:
   ```bash
   docker compose up --build -d
   ```
3. Open http://localhost:3000 and log in as `admin` / `admin123`.

| Page | URL |
|---|---|
| Web app | http://localhost:3000 |
| Swagger UI | http://localhost:8080/swagger-ui.html |
| RabbitMQ management (`ems` / `ems`) | http://localhost:15672 |
| Load balancer status | http://localhost:8085/lb/status |

> The credentials and JWT secret in this repository are for local development only. Change them before
> deploying anywhere public.

### Send measurements

As admin, create a client and a device, then assign the device to the client. Then run:

```bash
cd simulator
pip install -r requirements.txt
python simulator.py --device-id 1 --interval 1                  # one device
python multi_simulator.py --devices 1-20 --interval 1           # many devices
```

Each message represents 10 simulated minutes. Use `--date yyyy-mm-dd` to pick the simulated day. Running the
same device and day twice adds to the existing totals. To trigger an alert, set the device's maximum
consumption to `0.1` and simulate a day without data. The broker address is set in `simulator/config.json`.

### Run with Docker Swarm

`docker-stack.yml` reuses the volumes created by Docker Compose, so start the project with Compose at least once.

```bash
docker compose down
docker swarm init                                   # only once
docker compose build
docker stack deploy -c docker-stack.yml ems
docker service scale ems_monitoring-service=3       # the load balancer finds the new replica
docker stack rm ems                                 # stop
```

`docker stack deploy` does not read `.env`. For AI answers, set `GEMINI_API_KEY` in your shell first.

## CI/CD

The GitLab pipeline (`.gitlab-ci.yml`) builds the images and deploys the stack to Docker Swarm on an Azure VM.
A manual job restores the database dumps from `db/`.

## Project structure

```
├── auth/  user/  device/     # core services
├── monitoring/               # hourly aggregation and alerts
├── load-balancer/            # consistent hashing
├── chat/  websocket/         # support chat and real-time delivery
├── gateway/                  # routing and security
├── frontend/                 # React app
├── simulator/                # smart meter simulators (Python)
├── db/                       # database dumps
├── docs/                     # deployment diagram
├── docker-compose.yml        # local development
└── docker-stack.yml          # Docker Swarm
```

## Author

Iulia-Maria Timbuc
