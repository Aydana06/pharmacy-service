# Pharmacy Service — Эмнэлгийн эм, материалын нөөцийн систем

Эмнэлгийн эмийн сан дахь эм, материалын **хүлээн авалт, зарцуулалт, нөөцийн үлдэгдэл, тайлан**-г удирдах микросервис архитектуртай систем.

Spring Boot 3.2 / Java 21 дээр бүтээгдсэн бөгөөд сервисүүд хооронд **RabbitMQ event** болон **REST** дуудлагаар харилцана. Бүх хүсэлт нэг API Gateway-ээр дамжина.

---

## Агуулга

- [Архитектур](#архитектур)
- [Технологи](#технологи)
- [Сервисүүд](#сервисүүд)
- [Хурдан эхлэл](#хурдан-эхлэл)
- [Орчны хувьсагч](#орчны-хувьсагч)
- [API](#api)
- [Event flow](#event-flow)
- [RabbitMQ топологи](#rabbitmq-топологи)
- [Өгөгдлийн сан](#өгөгдлийн-сан)
- [Frontend](#frontend)
- [Асуудал шийдэх](#асуудал-шийдэх)

---

## Архитектур

```
                        ┌──────────────┐
                        │  front-end   │  (HTML/CSS/JS)
                        └──────┬───────┘
                               │ http://localhost:8080
                        ┌──────▼───────────────────────┐
                        │        api-gateway :8080     │
                        │  JWT шалгалт · CORS          │
                        │  CircuitBreaker · Logging    │
                        └──┬────────┬────────┬─────────┘
                           │        │        │
         ┌─────────────────┘        │        └──────────────────┐
         │                          │                           │
┌────────▼────────┐  ┌──────────────▼──────┐  ┌─────────────────▼────┐
│ auth-service    │  │ medicine-service    │  │ stock-service        │
│ :8085           │  │ :8081               │  │ :8082                │
│ JWT үүсгэх      │  │ Эмийн лавлах        │  │ Нөөц, хүлээн авалт   │
└────────┬────────┘  └──────────┬──────────┘  └────────┬─────────────┘
         │                      │   ▲ REST шалгалт      │
         │                      └───┴────────────────── ┤
         │                                              │ publish
         │                                   ┌──────────▼──────────┐
         │                                   │     RabbitMQ        │
         │                                   │  pharmacy.exchange  │
         │                                   └──────────┬──────────┘
         │                                              │ consume
         │                                   ┌──────────▼───────────┐
         │                                   │ consumption-service  │
         │                                   │ :8083                │
         │                                   │ Зарцуулалт · Тайлан  │
         │                                   └──────────┬───────────┘
         │                                              │
   ┌─────▼──────────────────────────────────────────────▼─────┐
   │  PostgreSQL 16 — auth_db · medicine_db · stock_db ·      │
   │                  consumption_db (Database per Service)   │
   └──────────────────────────────────────────────────────────┘
```

---

## Технологи

| Хэсэг | Технологи |
|---|---|
| Хэл / Runtime | Java 21 |
| Framework | Spring Boot 3.2.4, Spring Cloud Gateway 2023.0.1 |
| Аюулгүй байдал | Spring Security, JJWT 0.12.5, BCrypt (strength 12) |
| Өгөгдлийн сан | PostgreSQL 16, Spring Data JPA, Flyway |
| Message broker | RabbitMQ 3.12 (topic exchange + DLQ) |
| Уян хатан байдал | Resilience4j Circuit Breaker |
| Тайлан | Apache POI 5.2.5 (Excel), iText 5.5.13.3 (PDF) |
| Баримт | springdoc-openapi (Swagger UI) |
| Frontend | Vanilla HTML / CSS / JavaScript |
| Deployment | Docker, Docker Compose |

---

## Сервисүүд

| Сервис | Порт | DB | Үүрэг |
|---|---|---|---|
| `api-gateway` | 8080 | — | Routing, JWT баталгаажуулалт, CORS, circuit breaker, нэгдсэн Swagger |
| `auth-service` | 8085 | `auth_db` | Нэвтрэлт, JWT үүсгэх, хэрэглэгч удирдах |
| `medicine-service` | 8081 | `medicine_db` | Эм, материалын лавлах (CRUD, хайлт) |
| `stock-service` | 8082 | `stock_db` | Нөөцийн үлдэгдэл, хүлээн авалт, зарцуулалт, low-stock alert |
| `consumption-service` | 8083 | `consumption_db` | Зарцуулалтын бүртгэл, өдөр тутмын тайлан, Excel/PDF export |

**Дэд бүтэц:** PostgreSQL (5432), RabbitMQ (5672 / UI 15672), Redis (6379)

---

## Хурдан эхлэл

### Шаардлага

- Docker 24+ ба Docker Compose
- (Local build хийх бол) JDK 21, Maven 3.9+

### Ажиллуулах

```bash
git clone https://github.com/Aydana06/pharmacy-service.git
cd pharmacy-service

# Нууц үг, JWT secret-ээ тохируулах (доорх .env хэсгийг үзнэ үү)
cp .env.example .env

docker compose up --build
```

Эхний удаа build хийхэд 5–10 минут зарцуулагдаж болно. Бүх контейнер босмогц:

| Хаяг | Тайлбар |
|---|---|
| http://localhost:8080 | API Gateway |
| http://localhost:8080/swagger-ui.html | Нэгдсэн API баримт |
| http://localhost:15672 | RabbitMQ Management (`pharmacy` / `pharmacy123`) |

### Frontend нээх

`front-end/index.html`-г VS Code **Live Server** (порт 5500) эсвэл дурын static server-ээр ажиллуулна:

```bash
cd front-end
python3 -m http.server 5500
```

> CORS зөвшөөрөгдсөн origin-ууд нь `http://127.0.0.1:5500` ба `http://localhost:5173`. Өөр порт ашиглах бол `api-gateway/src/main/resources/application.yml` дахь `allowedOrigins`-д нэмнэ.

### Анхны хэрэглэгчид

`auth-service` эхлэх үедээ хоёр хэрэглэгчийг автоматаар үүсгэнэ (байхгүй тохиолдолд):

| Username | Role | Нууц үг (default) |
|---|---|---|
| `admin1` | ADMIN | `ADMIN_PASSWORD` env, default `admin` |
| `nurse1` | NURSE | `NURSE_PASSWORD` env, default `nurse` |

> Production-д эдгээр нууц үгийг **заавал** `.env`-ээр дарж бичнэ.

### Зогсоох

```bash
docker compose down        # контейнерүүдийг зогсооно
docker compose down -v     # өгөгдлийн сангийн volume-ыг бас устгана
```

---

## Орчны хувьсагч

`.env` файл (repo root):

```env
# JWT — Base64 encoded, 256 bit-ээс багагүй
APP_JWT_SECRET=<openssl rand -base64 32>
APP_JWT_EXPIRATION=86400000

# Seed хэрэглэгчид
ADMIN_PASSWORD=<хүчтэй нууц үг>
NURSE_PASSWORD=<хүчтэй нууц үг>

# PostgreSQL
POSTGRES_USER=postgres
POSTGRES_PASSWORD=<хүчтэй нууц үг>

# RabbitMQ
RABBITMQ_DEFAULT_USER=pharmacy
RABBITMQ_DEFAULT_PASS=<хүчтэй нууц үг>

# Бизнес логик
LOW_STOCK_THRESHOLD=5
```

JWT secret үүсгэх:

```bash
openssl rand -base64 32
```

> `APP_JWT_SECRET` нь бүх сервист **ижил** байх ёстой — эс бөгөөс gateway-ийн баталгаажуулсан token-г downstream сервис татгалзана.

---

## API

Бүх хүсэлт gateway (`http://localhost:8080`)-ээр дамжина. Хамгаалагдсан endpoint-д `Authorization: Bearer <token>` header шаардана.

### Auth

| Method | Path | Role | Тайлбар |
|---|---|---|---|
| POST | `/auth/login` | — | Нэвтрэх, JWT авах |
| GET | `/auth/validate` | — | Token хүчинтэй эсэх |
| GET | `/users` | ADMIN | Хэрэглэгчийн жагсаалт |
| POST | `/users/register` | ADMIN | Шинэ хэрэглэгч |
| PUT | `/users/{id}/change-password` | Өөрөө / ADMIN | Нууц үг солих |
| DELETE | `/users/{id}` | ADMIN | Идэвхгүй болгох (soft delete) |

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin1","password":"admin"}'
```

```json
{ "token": "eyJhbGciOi...", "role": "ADMIN", "userId": "..." }
```

### Medicine

| Method | Path | Role |
|---|---|---|
| GET | `/medicines?search=` | Нээлттэй |
| GET | `/medicines/{id}` | Нээлттэй |
| POST | `/medicines` | NURSE, ADMIN |
| PUT | `/medicines/{id}` | NURSE, ADMIN |
| DELETE | `/medicines/{id}` | ADMIN |

### Stock

| Method | Path | Role | Тайлбар |
|---|---|---|---|
| GET | `/stocks?location=` | Нээлттэй | Нөөцийн үлдэгдэл |
| GET | `/stocks/low-stock?threshold=5` | Нээлттэй | Дутагдалтай эмүүд |
| POST | `/stocks/receive` | Нэвтэрсэн | Бараа хүлээн авах → event |
| POST | `/stocks/consume` | Нэвтэрсэн | Эмчилгээнд зарцуулах → event |

```bash
curl -X POST http://localhost:8080/stocks/receive \
  -H "Authorization: Bearer $TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"medicineId":"<uuid>","quantity":50,"note":"1-р улирлын татан авалт"}'
```

### Reports

| Method | Path | Role | Тайлбар |
|---|---|---|---|
| GET | `/reports/summary?from=&to=` | NURSE, ADMIN | Нийлбэр тайлан (JSON) |
| GET | `/reports/daily?from=&to=` | NURSE, ADMIN | Өдөр тутмын задаргаа |
| GET | `/reports/export/excel?from=&to=` | NURSE, ADMIN | `.xlsx` татах |
| GET | `/reports/export/pdf?from=&to=` | NURSE, ADMIN | `.pdf` татах |

Огноо: `YYYY-MM-DD`. Хугацааны хязгаар 1 жил. Тайланд зөвхөн **ажлын өдрүүд** (Дав–Баа) багтана.

---

## Event flow

### Бараа хүлээн авах

```
POST /stocks/receive
   └─ medicine-service-ээс эм баталгаажуулна (REST)
   └─ stock.received event → pharmacy.exchange
         └─ stock.received.queue → StockSelfListener
               ├─ stocks.quantity += qty  (байхгүй бол шинээр үүсгэнэ)
               └─ stock_receipts мөр нэмнэ  (message_id = idempotency key)
```

### Зарцуулалт

```
POST /stocks/consume
   ├─ нөөц хүрэлцэх эсэхийг шалгана → хүрэхгүй бол 409
   ├─ stocks.quantity -= qty  (нэг транзакцид)
   ├─ material.consumed event → stock.consumed.queue
   │     └─ consumption-service: consumptions мөр нэмнэ (manual ACK)
   └─ үлдэгдэл threshold-оос доош бол stock.low_alert event
```

**Idempotency:** event бүр UUID `messageId` авч явдаг ба хэрэглэгч тал нь `message_id` UNIQUE багана руу бичихийн өмнө давхардлыг шалгана. Ингэснээр RabbitMQ дахин хүргэх үед бүртгэл хоёрдохгүй.

---

## RabbitMQ топологи

```
pharmacy.exchange (topic, durable)
├── stock.received     → stock.received.queue   → stock-service
├── material.consumed  → stock.consumed.queue   → consumption-service
└── stock.low_alert    → stock.alert.queue      → (одоогоор consumer байхгүй)

pharmacy.exchange.dlx (direct, durable)
├── stock.received.dead     → stock.received.queue-ийн DLQ
└── material.consumed.dead  → stock.consumed.queue-ийн DLQ
```

- Retry: 3 удаа, exponential backoff (1s → 2s → 4s, дээд тал нь 10s)
- Queue TTL: 5 минут (`x-message-ttl: 300000`) — дараа нь DLQ руу шилжинэ
- consumption-service нь **manual ACK** ашиглана: амжилттай хадгалсны дараа ACK, алдаа гарвал NACK → DLQ

---

## Өгөгдлийн сан

**Database per Service** загвар — сервис бүр өөрийн схемтэй, хооронд нь SQL join хийхгүй. Хүснэгтүүдийг Flyway (`src/main/resources/db/migration`) удирдана.

| DB | Хүснэгт | Гол багана |
|---|---|---|
| `auth_db` | `users` | username (UNIQUE), password (BCrypt), role, enabled |
| `medicine_db` | `medicines` | name (UNIQUE), unit, price |
| `stock_db` | `stocks` | (medicine_id, location) UNIQUE, quantity ≥ 0 |
| `stock_db` | `stock_receipts` | message_id (UNIQUE) |
| `consumption_db` | `consumptions` | medicine_id, nurse_id, consumed_at, message_id (UNIQUE) |

`medicine_id` нь сервис хоорондын лавлагаа бөгөөд **foreign key биш**. `medicine_name`-г денормализацилж хадгалдаг тул тайлан гаргахад medicine-service руу хүсэлт илгээхгүй.

`init-db.sql` нь PostgreSQL контейнер **анх үүсэх үед** нэмэлт database-үүдийг үүсгэнэ. Volume аль хэдийн байвал ажиллахгүй — шинээр үүсгэх бол `docker compose down -v`.

---

## Frontend

`front-end/` доторх статик хуудас (build хэрэггүй):

| Файл | Агуулга |
|---|---|
| `index.html` | Бүх дэлгэц (login, эмийн жагсаалт, нөөц, зарцуулалт, тайлан, хэрэглэгч) |
| `script.js` | API дуудлага, session удирдлага, dashboard логик |
| `style.css` | Загвар |

Token `sessionStorage`-д хадгалагдана (таб хаагдмагц устана). Gateway хаяг `script.js`-ийн эхний мөрөнд `GATEWAY` тогтмолоор тодорхойлогдоно.

---

## Асуудал шийдэх

| Шинж тэмдэг | Шалтгаан / Шийдэл |
|---|---|
| `medicine_db does not exist` | `init-db.sql` ажиллаагүй. `docker compose down -v` хийж дахин босгоно. |
| Бүх хүсэлт 401 | `APP_JWT_SECRET` сервисүүдэд ялгаатай, эсвэл Base64 биш утга өгсөн. |
| Frontend дээр CORS алдаа | Gateway-ийн `allowedOrigins`-д таны порт байхгүй. |
| `/stocks/receive` 200 буцаасан ч үлдэгдэл өөрчлөгдөхгүй | Event-driven тул бага зэрэг хоцрогдол байна. Удаан бол RabbitMQ Management-ээс `stock.received.queue` болон DLQ-г шалгана. |
| stock-service `Connection refused` | RabbitMQ бүрэн боссоны дараа сервис эхлэх ёстой. `docker compose logs rabbitmq`. |
| PDF дээр кирилл үсэг гарахгүй | `consumption-service/src/main/resources/fonts/ARIAL.TTF` classpath-д байгаа эсэхийг шалгана. |
| Flyway `validate` алдаа | Schema гараар өөрчлөгдсөн. Хөгжүүлэлтийн орчинд DB-г дахин үүсгэнэ. |

### Лог харах

```bash
docker compose logs -f stock-service
docker compose ps
```

---

## Хөгжүүлэлт

Нэг сервисийг дангаар нь ажиллуулах:

```bash
cd stock-service
./mvnw spring-boot:run
```

Урьдчилсан нөхцөл: PostgreSQL болон RabbitMQ ажиллаж байх (`docker compose up postgres rabbitmq`), мөн `SPRING_DATASOURCE_URL`-г `localhost`-руу заасан байх.

---