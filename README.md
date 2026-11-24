# Energy Management System – Tema 2

**Sisteme Distribuite - Tema 2: Comunicare Asincronă**
Universitatea Tehnică din Cluj-Napoca, 2026-2027

Tema 2 extinde sistemul Energy Management System din Tema 1 cu **comunicare asincronă prin RabbitMQ**:
- un **Monitoring Microservice** care primește măsurătorile de la dispozitive, calculează consumul
  pe oră și îl salvează în propria bază de date (`monitoring_db`);
- un **Device Data Simulator** (aplicație desktop în Python) care trimite măsurători la fiecare 10 minute;
- **sincronizarea datelor între microservicii prin evenimente** (useri și dispozitive), printr-un
  Synchronization Broker;
- un **grafic al consumului pe ore** pentru client, pentru o zi aleasă din calendar.

Roluri:
- **Administrator**: operații CRUD pe utilizatori și dispozitive, asignează dispozitive utilizatorilor
- **Client**: își vede dispozitivele și consumul de energie pe ore


## 1. Arhitectura

![Diagrama de deployment](docs/deployment-diagram.png)

| Componentă | Tehnologie | Port (container) | Expus pe host | Bază de date |
|---|---|---|---|---|
| **frontend** | React 18 + Vite, servit de nginx | 80 | **3000** | – |
| **gateway** (reverse proxy + API gateway) | Spring Cloud Gateway | 8080 | **8080** | – |
| **auth-service** | Spring Boot 3.5, JWT | 8083 | nu | `auth_db` |
| **user-service** | Spring Boot 3.5, JPA, AMQP | 8081 | nu | `user_db` |
| **device-service** | Spring Boot 3.5, JPA, AMQP | 8082 | nu | `device_db` |
| **monitoring-service** (nou) | Spring Boot 3.5, JPA, AMQP | 8084 | nu | `monitoring_db` |
| **rabbitmq** (nou, message broker) | RabbitMQ 3.13 + Management | 5672 / 15672 | **5672 / 15672** | – |
| **auth-db / user-db / device-db / monitoring-db** | PostgreSQL 16 | 5432 | 5434 / 5432 / 5433 / 5435 | – |
| **simulator** (nou, în afara Docker) | Python 3 + pika | – | – | – |

Microserviciile **nu sunt expuse** în afara Docker: tot traficul HTTP trece prin gateway (portul 8080).
Serviciile comunică între ele în rețeaua internă Docker `ds-net`, folosind numele containerelor.

Simulatorul **nu rulează în Docker**: e o aplicație desktop care rulează pe calculatorul gazdă și se
conectează la RabbitMQ prin portul expus `localhost:5672`.

### Comunicarea asincronă (RabbitMQ)

Sunt folosite două exchange-uri de tip **topic**, deci comunicare **publish-subscribe**: producătorul
publică într-un exchange fără să știe cine primește mesajul, iar fiecare consumator are **propria coadă**,
legată de exchange cu un tipar de routing key ales de el (abonarea).

```
                         SYNCHRONIZATION BROKER
user-service   ──publish user.created / user.deleted──────────▶┐
                                                               sync.exchange (topic)
device-service ──publish device.created / updated / deleted──▶┘
                    │ binding "user.*"   → coada sync.device-service → device-service
                    │ binding "device.*" → coada sync.monitoring     → monitoring-service

                         DATA COLLECTION BROKER
simulator.py ──publish device.<id>.measurement──▶ data.exchange (topic)
                    │ binding "device.*.measurement" → coada monitoring.measurements → monitoring-service
```

| Exchange | Coadă | Binding (abonare) | Consumator | Ce conține |
|---|---|---|---|---|
| `sync.exchange` | `sync.device-service` | `user.*` | device-service | useri creați / șterși |
| `sync.exchange` | `sync.monitoring` | `device.*` | monitoring-service | dispozitive create / modificate / șterse |
| `data.exchange` | `monitoring.measurements` | `device.*.measurement` | monitoring-service | măsurătorile de la simulator |

Tiparul la care se abonează monitoring-service se poate schimba din configurare (`MONITORING_SUBSCRIBE`),
de exemplu `device.3.measurement` pentru un singur dispozitiv.

Toate mesajele sunt JSON. Exemple:
```json
{ "type": "USER_CREATED", "userId": 5, "username": "ana", "role": "CLIENT" }
{ "type": "DEVICE_UPDATED", "deviceId": 3, "userId": 5, "name": "Frigider", "maxConsumption": 1.5 }
{ "timestamp": 1795039200000, "device_id": 3, "measurement_value": 0.0604 }
```

### Sincronizarea între microservicii

- **Utilizator nou**: user-service salvează utilizatorul și publică `user.created` (id + username + rol);
  device-service consumă mesajul și salvează id-ul în tabela `users` din `device_db`.
- **Utilizator șters**: user-service publică `user.deleted`; device-service eliberează dispozitivele
  userului și șterge copia lui.
- **Dispozitiv nou / modificat / asignat / șters**: device-service publică `device.created`,
  `device.updated` sau `device.deleted` (id, proprietar, nume, consum maxim); monitoring-service consumă
  mesajul și ține lista dispozitivelor și proprietarul fiecăruia în `monitoring_db`.

### Monitoring Microservice

- consumă măsurătorile din coada `monitoring.measurements` și **afișează în consolă** fiecare mesaj
  primit (`[DATA] received ...`);
- fiecare măsurătoare = energia consumată în 10 minute; serviciul le **adună pe ore**
  (tabela `hourly_consumption`: dispozitiv + oră + energie, fusul orar `Europe/Bucharest`);
- acceptă doar măsurători pentru dispozitive cunoscute (primite prin sincronizare);
- oferă endpoint-uri REST cu cele 24 de valori orare ale unei zile, folosite de graficul din frontend.

### Device Data Simulator

Aplicație desktop în Python (`simulator/`), care generează câte o măsurătoare pentru fiecare
**10 minute simulate** și o publică în `data.exchange`, cu routing key `device.<id>.measurement`.

Valoare = **sarcină de bază** (aleatoare, aleasă la pornire) × **factorul orei** × **fluctuație** (±15%):

| Interval | Factor | Explicație |
|---|---|---|
| 00–06 | 0.4 | noaptea, consum mic |
| 06–09 | 0.9 | dimineața |
| 09–17 | 0.7 | ziua |
| 17–22 | 1.5 | seara, vârf de consum |
| 22–24 | 0.8 | seara târziu |

### Securitate

Autentificarea e cea din Tema 1 (token JWT generat de auth-service, verificat în gateway).
Pentru Tema 2, clientul are acces și la propriul consum:

| Rol | Are acces la |
|---|---|
| **ADMIN** | tot |
| **CLIENT** | `GET /api/devices/user/{idPropriu}`, `GET /api/users/{idPropriu}`, `GET /api/monitoring/user/{idPropriu}/**` |
| oricine | `POST /api/auth/login`, `POST /api/auth/register`, Swagger UI |


## 2. Build și rulare

### Cerințe
- **Docker Desktop**, pornit
- **Python 3** (pentru simulator)
- Porturi libere: `3000`, `8080`, `5672`, `15672`, `5432`–`5435`

### Pornirea sistemului

Din folderul principal al proiectului:

```bash
docker compose up --build -d
docker compose ps
```

Sistemul e gata când toate cele **11 containere** sunt pornite.

| Ce | URL |
|---|---|
| **Aplicația web** | http://localhost:3000 |
| **Swagger UI** | http://localhost:8080/swagger-ui.html |
| **RabbitMQ Management** (`ems` / `ems`) | http://localhost:15672 |

Cont implicit de administrator: **`admin` / `admin123`**.

### Pornirea simulatorului

```bash
cd simulator
pip install -r requirements.txt
python simulator.py --device-id 3
```

| Argument | Implicit (din `config.json`) | Descriere |
|---|---|---|
| `--device-id` | `1` | id-ul dispozitivului pentru care se trimit date |
| `--interval` | `2` | secunde reale între două mesaje (fiecare mesaj = 10 minute simulate) |
| `--date` | ziua de azi | ziua simulată, `yyyy-mm-dd` |

Exemplu: `python simulator.py --device-id 3 --interval 0.5 --date 2026-11-21` simulează o zi întreagă
(144 de măsurători) în aproximativ un minut. Oprire cu `Ctrl + C`. Se pot porni mai multe simulatoare
în paralel, câte unul pentru fiecare dispozitiv. Conexiunea la RabbitMQ se configurează în
`simulator/config.json`.

### Comenzi utile

```bash
docker compose logs -f monitoring-service     # mesajele consumate din coadă
docker compose up --build -d monitoring-service   # rebuild pentru un serviciu
docker compose down                            # oprește containerele (datele se păstrează)
docker compose down -v                         # oprește și ȘTERGE datele din baze
```


## 3. Scenariu de test

1. Pornește containerele: `docker compose up --build -d`.
2. Pe http://localhost:3000, ca **admin**: creează un client și un dispozitiv, apoi asignează dispozitivul clientului.
3. Verifică **sincronizarea** prin cozi (în PowerShell: `| Select-String SYNC`):
   ```bash
   docker compose logs user-service | grep SYNC         # [SYNC] sent user.created ...
   docker compose logs device-service | grep SYNC       # [SYNC] received ... / [SYNC] sent device.updated ...
   docker compose logs monitoring-service | grep SYNC   # [SYNC] received {"type":"DEVICE_UPDATED", ...}
   ```
4. Pornește **simulatorul** pentru dispozitivul respectiv: `python simulator.py --device-id <id>`.
5. Verifică **consumatorul**: `docker compose logs -f monitoring-service` afișează mesajele extrase din coadă
   (`[DATA] received (device.<id>.measurement): {...}`) și totalul pe oră.
6. Autentifică-te ca **client**, alege ziua din calendar și vezi **graficul consumului pe ore**
   (OX: ora 0–23, OY: energia în kWh), pentru toate dispozitivele sau pentru unul anume.
7. Opțional, în RabbitMQ Management: exchange-urile `sync.exchange` și `data.exchange`, cozile și mesajele.


## 4. Endpoint-uri noi (monitoring-service, prin gateway, prefix `/api`)

| Metodă | Cale | Descriere | Acces |
|---|---|---|---|
| GET | `/monitoring/user/{userId}?date=yyyy-mm-dd` | Consumul total pe ore al dispozitivelor userului (24 de valori) | ADMIN, CLIENT-ul respectiv |
| GET | `/monitoring/user/{userId}/devices/{deviceId}?date=yyyy-mm-dd` | Consumul pe ore al unui dispozitiv al userului (24 de valori) | ADMIN, CLIENT-ul respectiv |

Răspuns: `[{ "hour": 0, "energy": 0.19 }, { "hour": 1, "energy": 0.2 }, ...]`

Documentația completă a tuturor serviciilor e în Swagger UI (definiția `monitoring-service` pentru cele de mai sus).
Endpoint-urile protejate cer token: login pe `auth-service` → copiezi tokenul → **Authorize**.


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


## 6. Configurare (variabile noi)

| Variabilă | Folosită de | Valoare în Docker |
|---|---|---|
| `SPRING_RABBITMQ_HOST` / `_USERNAME` / `_PASSWORD` | user, device, monitoring | `rabbitmq` / `ems` / `ems` |
| `MONITORING_SERVICE_URL` | gateway | `http://monitoring-service:8084` |
| `MONITORING_SUBSCRIBE` | monitoring-service | `device.*.measurement` (tiparul de abonare) |
| `SPRING_DATASOURCE_URL` | monitoring-service | `jdbc:postgresql://monitoring-db:5432/monitoring_db` |


## 7. Structura proiectului

```
energy-management-system/
├── docker-compose.yml
├── README.md
├── docs/deployment-diagram.png
├── db/                 # dump-urile bazelor de date
├── frontend/           # React: pagini admin/client + graficul consumului
├── gateway/            # rutare (inclusiv /api/monitoring), filtru JWT, Swagger UI
├── auth/               # login, register, JWT
├── user/               # CRUD utilizatori, publică evenimente user.*
├── device/             # CRUD dispozitive, consumă user.*, publică device.*
├── monitoring/         # NOU: consumă device.* și măsurătorile, consum pe ore
└── simulator/          # NOU: Device Data Simulator (Python, rulează în afara Docker)
```