# Energy Management System

**Sisteme Distribuite - Tema 1: Comunicare Request-Reply**
Universitatea Tehnică din Cluj-Napoca, 2026-2027

Platforma web prin care utilizatorii autentificati gestionează dispozitive inteligente de masurare
a consumului de energie. Sistemul este format din microservicii independente, rulate în containere,
orchestrate printr-un API Gateway care are si rol de reverse proxy, si pornite cu Docker Compose.

- **Administrator**: operatii CRUD pe utilizatori si dispozitive, asigneaza dispozitive utilizatorilor
- **Client**: se autentifica si vede dispozitivele asignate lui

---

## 1. Arhitectura

![Diagrama de deployment](docs/deployment-diagram.png)

| Componenta | Tehnologie | Port (container) | Expus pe host | Bază de date |
|---|---|---|---|---|
| **frontend** | React 18 + Vite, servit de nginx | 80 | **3000** | – |
| **gateway** (reverse proxy + API gateway) | Spring Cloud Gateway (WebFlux) | 8080 | **8080** | – |
| **auth-service** (Authorization Service) | Spring Boot 3.5, JWT | 8083 | nu | `auth_db` (Credential DB) |
| **user-service** (User Management) | Spring Boot 3.5, JPA | 8081 | nu | `user_db` |
| **device-service** (Device Management) | Spring Boot 3.5, JPA | 8082 | nu | `device_db` |
| **auth-db / user-db / device-db** | PostgreSQL 16 | 5432 | 5434 / 5432 / 5433 | – |

Microserviciile **nu sunt expuse** în afara Docker. Tot traficul din exterior trece prin gateway,
pe portul 8080. Serviciile comunica direct între ele, in reteaua interna Docker `ds-net`, folosind
numele containerelor (de exemplu `http://device-service:8082`).

### Fluxul cererilor

```
Browser (localhost:3000)
   │  HTTP/REST + JWT

Gateway :8080 ── validează JWT-ul, verifică rolul, rutează cererea și elimină prefixul /api
   ├── /api/auth/login, /api/auth/register ──▶ auth-service   ──▶ auth_db
   ├── /api/users/**                        ──▶ user-service   ──▶ user_db
   └── /api/devices/**                      ──▶ device-service ──▶ device_db

user-service ──(REST direct)──▶ auth-service    creare / modificare / ștergere credențiale
user-service ──(REST direct)──▶ device-service  înregistrare id user / eliberare dispozitive la ștergere
auth-service ──(REST direct)──▶ user-service    creare profil la înregistrare (register)
```

### Securitate

1. `POST /api/auth/login` verifică credențialele (hash BCrypt în `auth_db`) și returnează un
   **token JWT** semnat HS256, care conține `userId`, `role` și `username`. Tokenul e valabil 10 ore.
2. Frontend-ul trimite tokenul la fiecare cerere: `Authorization: Bearer <token>`.
3. Gateway-ul (`JwtAuthFilter`) verifică semnătura și expirarea, apoi aplică regulile pe roluri:

| Rol | Are acces la |
|---|---|
| **ADMIN** | tot |
| **CLIENT** | `GET /api/devices/user/{idPropriu}`, `GET /api/users/{idPropriu}` |
| oricine | `POST /api/auth/login`, `POST /api/auth/register`, Swagger UI |

Un token lipsă sau invalid duce la `401 Unauthorized`, iar o acțiune nepermisă pentru rolul respectiv
duce la `403 Forbidden`. Endpoint-urile interne (`/auth/credentials/**`) nu sunt rutate de gateway,
deci pot fi apelate doar din interiorul rețelei Docker.

### Consistența datelor între servicii

Fiecare serviciu are propria bază de date. Datele despre utilizatori se sincronizează prin apeluri REST:

- **Creare utilizator**: user-service salvează utilizatorul, apoi înregistrează id-ul în device-service
  (tabela `users` din `device_db`), apoi salvează credențialele în auth-service. Dacă un pas eșuează,
  tranzacția este anulată (rollback), iar pașii deja făcuți sunt compensați.
- **Ștergere utilizator**: user-service șterge utilizatorul, device-service eliberează dispozitivele lui,
  iar auth-service șterge credențialele.
- **Asignare dispozitiv**: device-service acceptă doar id-uri de utilizatori pe care le cunoaște.


## 2. Build și rulare

Din folderul principal al proiectului (cel care conține `docker-compose.yml`):

```bash
docker compose up --build
```

Primul build durează câteva minute, pentru că Maven și npm descarcă dependențele în containere.
Sistemul e gata când în loguri apare `Started ...Application` pentru toate serviciile Spring.

| Ce | URL |
|---|---|
| **Aplicația web** | http://localhost:3000 |
| **Swagger UI** (toate serviciile) | http://localhost:8080/swagger-ui.html |
| URL de bază pentru API | http://localhost:8080/api |

### Cont implicit

La prima pornire, user-service creează automat un administrator:

| Username | Parolă | Rol |
|---|---|---|
| `admin` | `admin123` | ADMIN |

Clienții noi își pot crea cont din pagina **Register**, sau îi poate crea administratorul.

### Comenzi utile

```bash
docker compose up -d                        # pornește în fundal
docker compose ps                           # starea containerelor
docker compose logs -f gateway              # logurile unui serviciu
docker compose up --build -d user-service   # rebuild doar pentru un serviciu, după modificări în cod
docker compose down                         # oprește și șterge containerele (datele se păstrează)
docker compose down -v                      # oprește și ȘTERGE toate datele din baze
```

---

## 3. Utilizarea aplicatiei

**Admin** (`admin` / `admin123`)
- tab-ul **Users**: creare, editare (parola lăsată goală rămâne neschimbată), ștergere utilizatori
- tab-ul **Devices**: creare, editare, ștergere dispozitive; din dropdown-ul **Assigned to**
  asignezi dispozitivul unui utilizator sau îl eliberezi

**Client**
- isi vede profilul și lista dispozitivelor asignate
- dacă deschide `/admin`, este redirecționat la pagina de client, iar gateway-ul răspunde cu `403`
  la endpoint-urile de admin

---

## 4. Documentația API (Swagger)

Deschide http://localhost:8080/swagger-ui.html și alege serviciul din **Select a definition**
(dreapta-sus): `auth-service`, `user-service`, `device-service`.

Pentru endpoint-urile protejate:
1. în **auth-service**, rulează `POST /auth/login` cu `{ "username": "admin", "password": "admin123" }`;
2. copiază valoarea câmpului `token`, fără ghilimele;
3. treci pe **user-service** sau **device-service**, apasă **Authorize**, lipește tokenul și apasă **Authorize**.
   Pasul trebuie repetat pentru fiecare definiție.

### Endpoint-uri (prin gateway, cu prefixul `/api`)

**auth-service**

| Metodă | Cale | Descriere | Acces |
|---|---|---|---|
| POST | `/auth/login` | Autentificare, returnează `{token, userId, username, role}` | public |
| POST | `/auth/register` | Creează un cont de CLIENT și returnează un token | public |

**user-service**

| Metodă | Cale | Descriere | Acces |
|---|---|---|---|
| GET | `/users` | Lista tuturor utilizatorilor | ADMIN |
| GET | `/users/{id}` | Un utilizator după id | ADMIN, CLIENT-ul respectiv |
| POST | `/users` | Creare utilizator | ADMIN |
| PUT | `/users/{id}` | Modificare utilizator | ADMIN |
| DELETE | `/users/{id}` | Ștergere utilizator (eliberează dispozitivele, șterge credențialele) | ADMIN |

**device-service**

| Metodă | Cale | Descriere | Acces |
|---|---|---|---|
| GET | `/devices` | Lista tuturor dispozitivelor | ADMIN |
| GET | `/devices/{id}` | Un dispozitiv după id | ADMIN |
| GET | `/devices/user/{userId}` | Dispozitivele unui utilizator | ADMIN, CLIENT-ul respectiv |
| POST | `/devices` | Creare dispozitiv | ADMIN |
| PUT | `/devices/{id}` | Modificare dispozitiv | ADMIN |
| DELETE | `/devices/{id}` | Ștergere dispozitiv | ADMIN |
| PUT | `/devices/{deviceId}/assign/{userId}` | Asignare dispozitiv unui utilizator | ADMIN |
| PUT | `/devices/{deviceId}/unassign` | Eliberare dispozitiv | ADMIN |

Endpoint-uri interne, folosite doar pentru comunicarea între servicii:
`POST/PUT/DELETE /auth/credentials/{userId}`, `POST /devices/users/{userId}`, `DELETE /devices/user/{userId}`.


## 5. Dump-ul bazelor de date

Dump-urile se află în folderul `db/`: `auth_db.sql`, `user_db.sql`, `device_db.sql`.

**Restaurarea dump-urilor**:

```bash
docker compose cp db/auth_db.sql auth-db:/tmp/auth_db.sql
docker compose exec auth-db psql -U postgres -d auth_db -f /tmp/auth_db.sql

docker compose cp db/user_db.sql user-db:/tmp/user_db.sql
docker compose exec user-db psql -U postgres -d user_db -f /tmp/user_db.sql

docker compose cp db/device_db.sql device-db:/tmp/device_db.sql
docker compose exec device-db psql -U postgres -d device_db -f /tmp/device_db.sql
```

Credențiale PostgreSQL: utilizator `postgres`, parolă `postgres`.



## 6. Configurare

Fiecare valoare poate fi setată printr-o variabilă de mediu (setată în `docker-compose.yml`).
Când lipsește, la rularea locală se folosește valoarea implicită.

| Variabilă | Folosită de | Valoare în Docker |
|---|---|---|
| `SPRING_DATASOURCE_URL` | auth, user, device | `jdbc:postgresql://<container-db>:5432/<baza>` |
| `JWT_SECRET` | auth-service, gateway (trebuie să fie identică) | cheia secretă comună |
| `AUTH_SERVICE_URL` | user-service, gateway | `http://auth-service:8083` |
| `USER_SERVICE_URL` | auth-service, gateway | `http://user-service:8081` |
| `DEVICE_SERVICE_URL` | user-service, gateway | `http://device-service:8082` |
| `VITE_API_URL` (argument de build) | frontend | `http://localhost:8080/api` |

---

