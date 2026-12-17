# 🍓 Strawberries Marketplace
Распределенная микросервисная система для онлайн-маркетплейса. Проект разрабатывается в рамках изучения сервисно-ориентированной архитектуры (SOA) и современных технологий на стеке Java/Spring.

## Архитектура
Система построена на принципах микросервисного взаимодействия с разделением на контракты (API) и реализации (service).

### Микросервисы:
| Сервис | Порт | Management | Назначение |
|---|---:|---:|---|
| Gateway Service | `8080` | `9080` | Единая точка входа, маршрутизация, service-token, rate limiting |
| Product Service | `8081` | `9081` | Каталог товаров и категорий (GraphQL + gRPC) |
| User Service | `8084` | `9082` | Пользователи, профили, сессии (REST + HATEOAS) |
| Order Service | `8083` | `9083` | Заказы и статусы (GraphQL + RabbitMQ) |
| Cart Service | `8085` | `9085` | Корзина (REST + Redis + gRPC) |

Инфраструктура: PostgreSQL (3 БД), Redis, RabbitMQ, Keycloak, OpenTelemetry Collector, Tempo, Prometheus, Alertmanager, Loki, Alloy, Grafana.

## Технологический стек
* Java 21, Spring Boot 4.0.x, Gradle (мультимодульная сборка)
* Spring Data JPA & Hibernate, PostgreSQL
* Redis (корзина, сессии, rate limiter)
* RabbitMQ (события заказов, retry/DLQ)
* GraphQL (Netflix DGS), gRPC, REST + HATEOAS
* MapStruct, Lombok, SpringDoc OpenAPI
* Spring Security, OAuth2 Resource Server, Keycloak (OIDC)
* Spring Boot Actuator, Micrometer, Prometheus
* OpenTelemetry, Tempo, Loki, Alloy, Grafana
* Docker & Docker Compose

## Структура проекта
```text
Strawberries/
├── api/                     # Контракты (user, product, order, cart, RPC)
├── event/
│   └── order-events-contract # События заказов для RabbitMQ
├── infra/                   # Конфигурации Keycloak, OTel, Tempo, Prometheus, Loki, Grafana
├── service/                 # Реализации микросервисов
├── runtime-logs/            # Файлы логов для Alloy/Loki (создается автоматически)
└── docker-compose.yml
```

## Быстрый запуск
```bash
docker compose up --build
```

После запуска:
* Gateway (единая точка входа): `http://localhost:8080`
* Grafana: `http://localhost:3000` (`admin` / `admin-dev-only`)
* Prometheus: `http://localhost:9090`
* Tempo: `http://localhost:3200`
* Loki: `http://localhost:3100`
* Keycloak: `http://localhost:8180` (`admin` / `admin-dev-only`)

## Развертывание через Jenkins
Jenkins запускается в отдельном контейнере и разворачивает весь стек на том же устройстве через Docker socket (без внешнего registry).

Требования: Docker Desktop (Windows/macOS) или Docker Engine + Docker Compose (Linux). Для всего стека рекомендуется не менее 8 ГБ ОЗУ на устройстве.

### Запуск Jenkins
Windows (PowerShell):
```powershell
.\jenkins\start-jenkins.ps1
```
Linux/macOS:
```bash
chmod +x jenkins/start-jenkins.sh
./jenkins/start-jenkins.sh
```
Скрипт собирает образ Jenkins, поднимает его на `http://localhost:8088` и автоматически создаёт job `strawberries-deploy` (через Configuration as Code), настроенный на `Jenkinsfile` из `https://github.com/temameta/Strawberries.git` (ветка `master`).

Доступ в Jenkins: `admin` / `strawberries` (можно переопределить переменными окружения `JENKINS_ADMIN_ID` и `JENKINS_ADMIN_PASSWORD` перед запуском скрипта).

> Важно: Jenkins забирает код из GitHub, поэтому перед первым запуском закоммитьте и отправьте изменения (включая `Jenkinsfile`, `jenkins/`, `docker-compose.yml`, `infra/` и Dockerfile'ы) в ветку `master`.

Для запуска развертывания откройте job `strawberries-deploy` и нажмите **Build Now**. Этапы пайплайна:
1. **Checkout** — получение кода из репозитория в `jenkins/workspace`.
2. **Prepare** — проверка Docker/Compose, подготовка каталогов логов.
3. **Tests** — запуск инфраструктуры (БД, Redis, RabbitMQ, Keycloak) и `gradle test` в контейнере `gradle:8.14-jdk21` в сети стека.
4. **Build images** — последовательная сборка Docker-образов 5 сервисов с кэшированием Gradle-зависимостей (BuildKit).
5. **Deploy** — `docker compose up -d --remove-orphans` для всего стека.
6. **Verify** — проверка `/actuator/health` всех пяти сервисов.

После успешного пайплайна сервисы доступны по адресам из раздела «После запуска».

Полезные команды:
```bash
# остановить Jenkins (данные Jenkins сохраняются в volume strawberries-jenkins-home)
docker compose -f jenkins/docker-compose.yml down
# остановить Jenkins и удалить его данные/историю сборок
docker compose -f jenkins/docker-compose.yml down -v
# остановить развернутый стек (данные БД сохраняются)
docker compose down
```
Переопределить репозиторий/ветку можно переменными `GIT_URL` и `GIT_BRANCH` перед запуском скрипта (или изменить значения по умолчанию в `jenkins/docker-compose.yml`).

### Пользователи
**Keycloak (OIDC):**
| Логин | Пароль | Роли |
|---|---|---|
| `user` | `password` | USER |
| `admin` | `password` | USER, ADMIN |

**User Service (form login):**
| Email | Пароль | Роль |
|---|---|---|
| `admin@strawberries.org` | `password` | ADMIN |
| `user@strawberries.org` | `password` | USER |

Вход в marketplace через gateway: `POST /login` (поля `username` и `password`), профиль — `GET /api/users/me`.

### Основные маршруты через gateway
* Каталог (GraphQL): `POST http://localhost:8080/api/products/graphql`
* Заказы (GraphQL): `POST http://localhost:8080/api/orders/graphql`
* Корзина: `http://localhost:8080/api/cart/**`
* Пользователи: `http://localhost:8080/api/users/**`

Swagger UI User Service: `http://localhost:8084/swagger-ui/index.html`

## Безопасность
* **Keycloak/OIDC**: realm `strawberries`, роли `USER`, `ADMIN`, `SERVICE`.
* **JWT Resource Server**: Product, Order, Cart и internal-API User Service проверяют подпись, `iss`, `exp`, `sub` и **audience** каждого сервиса.
* **Service-to-service**: gateway получает token по `client_credentials` (`gateway-service-client`) и автоматически добавляет `Authorization: Bearer ...` к вызовам Product/Order/Cart. Прямой вызов защищенного сервиса без токена возвращает `401`.
* **Rate limiting**: Redis rate limiter на маршрутах заказов и корзины (`20 req/s`, `burst 40`).
* **Метод-безопасность**: `@EnableMethodSecurity` в защищенных сервисах.
* **Сессии**: HttpOnly/SameSite cookie, тайм-аут 30 минут, сессии User Service в Redis, CSRF для сессионных запросов.
* **Actuator**: management-порты привязаны к `127.0.0.1`, наружу отдаются только `health` и `prometheus`.

Получить service-token вручную:
```bash
curl -X POST http://localhost:8180/realms/strawberries/protocol/openid-connect/token \
  -H "Content-Type: application/x-www-form-urlencoded" \
  -d "grant_type=client_credentials" \
  -d "client_id=gateway-service-client" \
  -d "client_secret=gateway-service-secret"
```

## Наблюдаемость
* **Actuator/Prometheus**: каждый сервис отдает `/actuator/health`, `/actuator/prometheus`, `/livez`, `/readyz` на management-порту.
* **Метрики**: HTTP golden signals (rate, errors, latency SLO), JVM, Hikari, Redis, RabbitMQ.
* **Трассировка**: W3C `traceparent`, OpenTelemetry → OTel Collector → Tempo; 100% sampling в dev.
* **Логи**: structured logging ECS в `runtime-logs/*.log`, Alloy → Loki.
* **Корреляция**: `X-Request-Id`, `trace_id`, `span_id` в MDC и в каждой строке лога.
* **Grafana**: datasources Prometheus/Tempo/Loki, dashboard `Strawberries Golden Signals` (HTTP rate, 5xx ratio, p95, JVM heap, логи).
* **Алерты**: сервис недоступен, высокий процент 5xx (Prometheus → Alertmanager).

## Тайм-ауты и устойчивость
* Gateway HTTP-клиент: connect `500 ms`, response `4 s`.
* Redis: connect `500 ms`, timeout `1 s`; сессия `30 m`.
* PostgreSQL Hikari: pool `10`, connection timeout `1 s`.
* RabbitMQ: connection timeout `1 s`, publisher confirms/returns, mandatory, retry с backoff.
* gRPC: deadline `3 s` на каждый вызов, keep-alive и idle timeout для каналов.
* Graceful shutdown: `server.shutdown=graceful`, фаза завершения `20 s`.
* Rate limiter на gateway и retry слушателей RabbitMQ.

## Особенности реализации
1. User Service
   * Soft Delete, PATCH через MapStruct, HATEOAS, RFC 7807.
   * BCrypt-хэши паролей, частичные уникальные индексы PostgreSQL.
2. Product Service
   * Демонстрационные товары при первом запуске на пустой БД.
   * Цена и скидка доступны по gRPC.
3. Order Service
   * `order.created` / `order.cancelled` через RabbitMQ.
   * Product Service уменьшает/восстанавливает остатки по событиям.
4. Gateway Service
   * Единая точка входа, CORS, security headers, service-token, rate limiting.
