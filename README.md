# Energy Management System – Tema 3

**Sisteme Distribuite - Tema 3: WebSockets și Load Balancing**
Universitatea Tehnică din Cluj-Napoca, 2026-2027

Tema 3 extinde sistemul din Tema 1 și Tema 2 cu:
- **notificări în timp real prin WebSocket**: când consumul pe oră al unui dispozitiv depășește consumul
  maxim, **doar proprietarul dispozitivului** primește imediat o alertă în pagină;
- **customer support prin chat**: un chatbot cu **13 reguli** (răspunsuri predefinite); mesajele care nu se
  potrivesc cu nicio regulă sunt trimise la un **AI** (Google Gemini); separat, clientul poate vorbi
  **în timp real cu administratorul**;
- **load balancing**: microserviciul de monitoring rulează în **mai multe replici** (Docker Swarm), toate cu
  **aceeași bază de date**; un **Load Balancer** împarte măsurătorile între replici prin **consistent hashing**
  (același dispozitiv ajunge mereu la aceeași replică);
- un **WebSocket Microservice** separat, care consumă din cozi notificările și mesajele de chat și le
  livrează în browser.

Roluri:
- **Administrator**: CRUD pe utilizatori și dispozitive, asignare dispozitive, **chat cu clienții**
- **Client**: își vede dispozitivele și consumul pe ore, primește **alerte de supraconsum**, folosește
  **chatul de suport** (bot + AI sau administrator)


## 1. Arhitectura

![Diagrama de deployment](docs/deployment-diagram3.drawio.png)

| Componentă | Tehnologie | Port (container) | Expus pe host | Bază de date |
|---|---|---|---|---|
| **frontend** | React 18 + Vite + STOMP (`@stomp/stompjs`), servit de nginx | 80 | **3000** | – |
| **gateway** (reverse proxy) | Spring Cloud Gateway (REST + WebSocket) | 8080 | **8080** | – |
| **auth-service** | Spring Boot 3.5, JWT | 8083 | nu | `auth_db` |
| **user-service** | Spring Boot 3.5, JPA, AMQP | 8081 | nu | `user_db` |
| **device-service** | Spring Boot 3.5, JPA, AMQP | 8082 | nu | `device_db` |
| **monitoring-service** (×2 replici) | Spring Boot 3.5, JPA, AMQP | 8084 | nu | `monitoring_db` (**comună**) |
| **load-balancer** (nou) | Spring Boot 3.5, AMQP | 8085 | **8085** (`/lb/status`) | – |
| **chat-service** (nou, Customer Support) | Spring Boot 3.5, AMQP, Gemini API | 8086 | nu | – (istoric în memorie) |
| **websocket-service** (nou) | Spring Boot 3.5, WebSocket + STOMP, AMQP | 8087 | nu | – |
| **rabbitmq** | RabbitMQ 3.13 + Management | 5672 / 15672 | **5672 / 15672** | – |
| **auth-db / user-db / device-db / monitoring-db** | PostgreSQL 16 | 5432 | 5434 / 5432 / 5433 / 5435 | – |
| **simulator** (în afara Docker) | Python 3 + pika | – | – | – |

Tot traficul din browser (REST și WebSocket) trece prin **gateway** (`localhost:8080`). Microserviciile
comunică în rețeaua internă `ds-net` folosind numele serviciilor.

### Comunicarea prin RabbitMQ

```
                         SYNCHRONIZATION BROKER
user-service / device-service ──▶ sync.exchange ──▶ sync.device-service / sync.monitoring

                         DATA COLLECTION BROKER + LOAD BALANCING
simulator ──▶ data.exchange ──▶ device.data.collection ──▶ LOAD BALANCER (consistent hashing)
                                                               │
                                 ┌─────────────────────────────┴───────────────┐
                                 ▼                                             ▼
                        monitoring.ingest.1                           monitoring.ingest.2
                                 ▼                                             ▼
                      monitoring (replica 1)                        monitoring (replica 2)
                                 └──────────────┬──────────────────────────────┘
                                                ▼
                                    monitoring_db (o singură bază)

                         NOTIFICĂRI ȘI CHAT
monitoring (toate replicile) ──▶ notification.exchange ──▶ websocket.notifications ─┐
chat-service                 ──▶ chat.exchange         ──▶ websocket.chat ──────────┤
                                                                                     ▼
                                                     websocket-service ──STOMP──▶ browser
```

| Exchange | Coadă | Binding | Producător | Consumator |
|---|---|---|---|---|
| `sync.exchange` | `sync.device-service` | `user.*` | user-service | device-service |
| `sync.exchange` | `sync.monitoring` | `device.*` | device-service | monitoring (toate replicile, *competing consumers*) |
| `data.exchange` | `device.data.collection` | `device.*.measurement` | simulator | **load-balancer** |
| *(default)* | `monitoring.ingest.<N>` | – | load-balancer | replica N de monitoring |
| `notification.exchange` | `websocket.notifications` | `notification.*` | monitoring (toate replicile) | websocket-service |
| `chat.exchange` | `websocket.chat` | `chat.*` | chat-service | websocket-service |

### Load Balancing (load-balancer)

- Este **singurul consumator** al cozii centrale `device.data.collection`.
- Pentru fiecare măsurătoare alege replica prin **consistent hashing** pe `device_id`: fiecare replică ocupă
  100 de puncte (noduri virtuale) pe un inel de hash-uri (MD5), iar dispozitivul merge la prima replică de pe
  inel după `hash("device-<id>")`. Mesajul e publicat în coada replicii: `monitoring.ingest.<N>`.
- **De ce nu round robin:** consumul se adună pe oră într-un singur rând din DB (dispozitiv + oră).
  Cu round robin, două replici ar modifica același rând în paralel. Cu hashing, un dispozitiv e procesat
  mereu de aceeași replică.
- **De ce „consistent”:** când se adaugă sau se scoate o replică, se mută doar dispozitivele din „felia” ei,
  nu toate (ca la `id % N`). Test: din 10.000 de dispozitive, distribuția pe 2 replici e ~51% / 49%, iar
  la trecerea la 3 replici se mută doar cele ~3.000 care ajung pe replica nouă.
- **Număr dinamic de replici:**
  - din **configurare**: `LB_REPLICAS` (cozile `monitoring.ingest.1..N` sunt create la pornire, durabile);
  - din **cod**: la fiecare 5 s, load balancer-ul citește din API-ul de management RabbitMQ ce cozi
    `monitoring.ingest.*` au consumatori și reconstruiește inelul (ex. `docker service scale` → replica
    nouă apare automat).
- `GET http://localhost:8085/lb/status`: replicile active și câte mesaje a primit fiecare;
  `GET http://localhost:8085/lb/route/{deviceId}`: la ce replică merge un dispozitiv.

### Replicile de monitoring

- Fiecare replică are `REPLICA_ID` (în Swarm: `{{.Task.Slot}}` → 1, 2, 3…) și consumă **doar** din
  `monitoring.ingest.<REPLICA_ID>`.
- Toate replicile folosesc **aceeași bază de date** `monitoring_db`.
- Cererile REST pentru grafic (`/api/monitoring/**`) sunt împărțite de Swarm între replici.

### Notificări de supraconsum

1. Monitoring adună măsurătoarea la consumul orei. Dacă totalul trece de `maxConsumption` al
   dispozitivului (o singură dată pe oră, în momentul depășirii), publică un eveniment în
   `notification.exchange` cu `userId`-ul proprietarului.
2. websocket-service îl consumă și îl trimite **doar acelui utilizator** (`/user/queue/notifications`).
3. În pagina clientului apare alerta (dispare după 5 secunde). Fiecare dispozitiv are alerta lui.

### Customer support (chat-service)

Clientul are două conversații separate în fereastra de chat:

- **Bot**:
  1. **reguli** (`RuleEngine`): 13 reguli pe cuvinte cheie (salut, adăugare dispozitiv, dispozitivele mele,
     consum maxim, notificări, grafic, parolă, ștergere cont, sfaturi de economisire, senzori/simulator,
     vorbește cu un om, mulțumesc, la revedere), în engleză și română;
  2. dacă nicio regulă nu se potrivește → mesajul e trimis la **AI** (`AiService`, Google Gemini);
     răspunsul apare ca „AI assistant”;
  3. dacă nici AI-ul nu răspunde → mesaj de rezervă care trimite clientul la tab-ul Admin.
- **Admin**: mesajele merg în timp real la administrator (tab-ul *Chat* din pagina de admin), iar
  răspunsurile lui ajung doar la clientul respectiv.

Procesarea (reguli/AI) este asincronă: cererea HTTP întoarce `202 Accepted`, iar răspunsul vine prin WebSocket.

### WebSocket (websocket-service)

- Endpoint STOMP: `ws://localhost:8080/ws` (prin gateway).
- Destinații: `/user/queue/notifications`, `/user/queue/chat` (per utilizator), `/topic/admin/chat` (doar ADMIN).

### Securitate

- **REST**: tokenul JWT e verificat în gateway, care adaugă `X-User-Id`, `X-User-Role`, `X-Username`;
  identitatea în chat vine din token, nu din ce trimite clientul.
- **WebSocket**: la `CONNECT`, websocket-service validează tokenul JWT (header `Authorization`). La
  `SUBSCRIBE`, un utilizator are voie doar la cozile lui (`/user/queue/...`); `/topic/admin/**` e permis doar
  rolului ADMIN. Astfel un client nu poate primi notificările sau mesajele altui client.
- Cheia AI stă în fișierul `.env` (nu în cod, nu pe git).

| Rol | Are acces la |
|---|---|
| **ADMIN** | tot |
| **CLIENT** | `GET` pe propriile date (users, devices, monitoring), `POST /api/chat/messages`, `GET /api/chat/history` |
| oricine | `POST /api/auth/login`, `POST /api/auth/register`, Swagger UI |


## 2. Build și rulare

### Cerințe
- **Docker Desktop**, pornit
- **Python 3** (pentru simulator)
- O cheie gratuită **Google Gemini** de pe https://aistudio.google.com/apikey (pentru partea de AI)

### Cheia AI
În folderul principal se creează fișierul `.env` (este în `.gitignore`):
```
GEMINI_API_KEY=cheia_ta
```
Fără cheie, chatbot-ul funcționează doar cu reguli.

### Varianta 1: Docker Compose (dezvoltare)
```bash
docker compose up --build -d
docker compose ps
```
Pornește 2 replici de monitoring (`monitoring-service`, `monitoring-service-2`) și toate serviciile noi.

### Varianta 2: Docker Swarm (cu replici)
```powershell
docker compose down
docker swarm init                      # o singură dată
docker compose build                   # construiește imaginile ems/*:latest
$env:GEMINI_API_KEY = (Get-Content .env | Select-String "GEMINI_API_KEY").ToString().Split("=",2)[1]
docker stack deploy -c docker-stack.yml ems
docker service ls                      # ems_monitoring-service trebuie să fie 2/2
```
Scalare din mers și oprire:
```bash
docker service scale ems_monitoring-service=3
docker stack rm ems
```
`docker-stack.yml` folosește aceleași volume ca docker-compose (datele se păstrează).

| Ce | URL |
|---|---|
| **Aplicația web** | http://localhost:3000 |
| **Swagger UI** | http://localhost:8080/swagger-ui.html |
| **RabbitMQ Management** (`ems` / `ems`) | http://localhost:15672 |
| **Load balancer status** | http://localhost:8085/lb/status |

Cont implicit de administrator: **`admin` / `admin123`**.

### Simulatorul
```bash
cd simulator
pip install -r requirements.txt
python simulator.py --device-id 10 --interval 1 --date 2026-12-21
python multi_simulator.py --devices 10,11,12 --interval 1 --date 2026-12-21
python multi_simulator.py --devices 1-10000 --interval 0          # test de încărcare
```
| Argument | Descriere |
|---|---|
| `--device-id` / `--devices` | un dispozitiv / listă (`10,11`) sau interval (`1-20`) |
| `--interval` | secunde reale între pași (un pas = 10 minute simulate) |
| `--date` | ziua simulată (`yyyy-mm-dd`); pentru o alertă nouă se folosește o zi fără date |

### Comenzi utile
```bash
docker compose logs -f load-balancer                             # [LB] device X -> monitoring.ingest.N
docker compose logs -f monitoring-service monitoring-service-2   # [DATA] ... / [ALERT] sent ...
docker compose logs -f chat-service websocket-service            # [CHAT] / [AI] / [WS]
docker service logs -f ems_load-balancer                         # în Swarm
```


## 3. Scenariu de test

1. Pornește sistemul (compose sau Swarm).
2. Deschide două ferestre separate (ex. normal + InPrivate): una ca **admin**, una ca **client**.
3. **Chat bot**: clientul deschide „💬 Support” → tab **Bot** → `hello`, `How do I add a device?`,
   `I forgot my password` → răspunde *Support bot*; `What is a kWh?` → răspunde *AI assistant*.
4. **Chat cu adminul**: clientul trece pe tab-ul **Admin** și scrie; adminul vede mesajul în tab-ul **Chat**
   și răspunde; răspunsul apare imediat la client.
5. **Notificare**: adminul pune unui dispozitiv al clientului *Max consumption* = `0.1`; se pornește
   `python simulator.py --device-id <id> --interval 1 --date <zi nouă>` → clientul primește alerta ⚠
   (alt client nu primește nimic).
6. **Load balancing**: `python multi_simulator.py --devices 1-20 --interval 1`; în logurile load
   balancer-ului se vede împărțirea pe `monitoring.ingest.1` / `.2` (același dispozitiv mereu pe aceeași
   replică); http://localhost:8085/lb/status arată distribuția.
7. **Replici dinamice**: `docker service scale ems_monitoring-service=3` → în logurile load balancer-ului
   apare `[LB] monitoring replicas on the ring: [1, 2, 3]`.


## 4. Endpoint-uri noi (prin gateway, prefix `/api`)

| Metodă | Cale | Descriere | Acces |
|---|---|---|---|
| POST | `/chat/messages` | mesaj de la client; body `{ "text": "...", "target": "BOT" \| "ADMIN" }` | CLIENT |
| GET | `/chat/history` | conversațiile clientului (ambele canale) | CLIENT |
| GET | `/chat/admin/conversations` | conversațiile cu administratorul ale tuturor clienților | ADMIN |
| POST | `/chat/admin/reply/{userId}` | răspunsul adminului; body `{ "text": "..." }` | ADMIN |
| WS | `/ws` | conexiunea STOMP (token JWT la CONNECT) | autentificat |

Load balancer (direct, fără gateway): `GET :8085/lb/status`, `GET :8085/lb/route/{deviceId}`.

Endpoint-urile de monitoring din Tema 2 au rămas neschimbate.


## 5. Dump-ul bazelor de date

Dump-urile se află în folderul `db/`: `auth_db.sql`, `user_db.sql`, `device_db.sql`, `monitoring_db.sql`.

**Crearea dump-urilor** (cu containerele pornite):

```bash
docker compose exec auth-db pg_dump -U postgres -d auth_db --clean --if-exists -f /tmp/auth_db.sql
docker compose cp auth-db:/tmp/auth_db.sql db/auth_db.sql

docker compose exec user-db pg_dump -U postgres -d user_db --clean --if-exists -f /tmp/user_db.sql
docker compose cp user-db:/tmp/user_db.sql db/user_db.sql

docker compose exec device-db pg_dump -U postgres -d device_db --clean --if-exists -f /tmp/device_db.sql
docker compose cp device-db:/tmp/device_db.sql db/device_db.sql

docker compose exec monitoring-db pg_dump -U postgres -d monitoring_db --clean --if-exists -f /tmp/monitoring_db.sql
docker compose cp monitoring-db:/tmp/monitoring_db.sql db/monitoring_db.sql
```

**Restaurarea dump-urilor** (cu containerele pornite):

```bash
docker compose cp db/auth_db.sql auth-db:/tmp/auth_db.sql
docker compose exec auth-db psql -U postgres -d auth_db -f /tmp/auth_db.sql

docker compose cp db/user_db.sql user-db:/tmp/user_db.sql
docker compose exec user-db psql -U postgres -d user_db -f /tmp/user_db.sql

docker compose cp db/device_db.sql device-db:/tmp/device_db.sql
docker compose exec device-db psql -U postgres -d device_db -f /tmp/device_db.sql

docker compose cp db/monitoring_db.sql monitoring-db:/tmp/monitoring_db.sql
docker compose exec monitoring-db psql -U postgres -d monitoring_db -f /tmp/monitoring_db.sql
```

Credențiale PostgreSQL: `postgres` / `postgres`.


## 6. Configurare (variabile noi în Tema 3)

| Variabilă | Folosită de | Valoare |
|---|---|---|
| `REPLICA_ID` | monitoring-service | `1`, `2` (compose) / `{{.Task.Slot}}` (Swarm) |
| `LB_REPLICAS` | load-balancer | `2` (numărul de replici așteptate) |
| `LB_AUTO_DETECT` | load-balancer | `true` (detectarea dinamică a replicilor) |
| `LB_MANAGEMENT_URL` | load-balancer | `http://rabbitmq:15672` |
| `AI_PROVIDER` | chat-service | `gemini` (sau `ollama` pentru un model local, `none` fără AI) |
| `GEMINI_API_KEY` | chat-service | din `.env` |
| `GEMINI_MODEL` | chat-service | `gemini-3.5-flash-lite` |
| `JWT_SECRET` | websocket-service (și auth, gateway) | același secret pentru validarea tokenului |
| `CHAT_SERVICE_URL` / `WEBSOCKET_SERVICE_URL` | gateway | `http://chat-service:8086` / `ws://websocket-service:8087` |


## 7. Structura proiectului

```
energy-management-system/
├── docker-compose.yml   # rulare cu Docker Compose
├── docker-stack.yml     # NOU: rulare în Docker Swarm (monitoring cu replici)
├── .env                 # NOU: GEMINI_API_KEY (nu se urcă pe git)
├── README.md
├── docs/deployment-diagram.png
├── db/                  # dump-urile bazelor de date
├── frontend/            # React: admin/client, grafic, chat (ChatBox, AdminChat), notificări
├── gateway/             # rutare REST + WebSocket (/ws), filtru JWT
├── auth/  user/  device/
├── monitoring/          # consum pe ore, coadă dedicată pe replică, alerte de supraconsum
├── load-balancer/       # NOU: consistent hashing, replici dinamice
├── chat/                # NOU: customer support (reguli + AI Gemini) + chat cu adminul
├── websocket/           # NOU: STOMP over WebSocket (notificări + chat)
└── simulator/           # simulator.py + multi_simulator.py (NOU, mai multe dispozitive)
```
