## 1. Запуск Jenkins вручную (если `start-jenkins.ps1` не сработал)

Из корня проекта в PowerShell:

```powershell
$HostWorkspace = Join-Path (Get-Location) "jenkins\workspace"
New-Item -ItemType Directory -Force -Path $HostWorkspace | Out-Null
$HostPath = (Resolve-Path $HostWorkspace).Path

$Drive = $HostPath.Substring(0,1).ToLower()
$Rest = $HostPath.Substring(2).Replace('\','/')
$ContainerPath = "/run/desktop/mnt/host/$Drive$Rest"

$env:JENKINS_WORKSPACE_HOST_PATH = $HostPath
$env:JENKINS_WORKSPACE_CONTAINER_PATH = $ContainerPath

docker compose -f jenkins\docker-compose.yml up -d --build
```

Linux/macOS: `chmod +x jenkins/start-jenkins.sh && ./jenkins/start-jenkins.sh`

Дальше:
1. Открыть `http://localhost:8088`, войти `admin` / `strawberries`.
2. Job `strawberries-deploy` → **Build Now** (`RUN_TESTS` не включать).
3. Дождаться зелёного пайплайна (~5–10 минут).

Бизнес-запросы идут через gateway: `http://localhost:8080`, заголовок `Content-Type: application/json`.

## 2. Бизнес-сценарии (Postman/Insomnia, тело raw JSON)

### 2.1. Каталог товаров
`POST http://localhost:8080/api/products/graphql`

```json
{
  "query": "{ products(page: 0, size: 20) { totalElements content { id name price quantity category { name } } } }"
}
```

Ожидаемо: 4 товара (Strawberry 100, Raspberry 80, Blueberry 60, Apple 200).  
Скопировать `id` товаров Strawberry и Apple.

### 2.2. Создание заказа
`POST http://localhost:8080/api/orders/graphql`

```json
{
  "query": "mutation CreateOrder($input: CreateOrder!) { createOrder(input: $input) { id status totalPrice address items { productId productAmount } } }",
  "variables": {
    "input": {
      "userId": "11111111-1111-1111-1111-111111111111",
      "items": [
        { "productId": "<ID Strawberry>", "productAmount": 2 },
        { "productId": "<ID Apple>", "productAmount": 3 }
      ],
      "address": "Moscow, Red Square 1",
      "totalPrice": 1060.00
    }
  }
}
```

Ожидаемо: `status: CREATED`, сохранить `id` заказа.  
Через 1–2 сек повторить запрос каталога — остатки уменьшатся на 2 и 3 (например, 100 → 98, 200 → 197).

### 2.3. Отмена заказа
`POST http://localhost:8080/api/orders/graphql`

```json
{
  "query": "mutation CancelOrder($input: CancelOrder!) { cancelOrder(input: $input) { id status } }",
  "variables": { "input": { "orderId": "<ID заказа из 2.2>" } }
}
```

Ожидаемо: `status: CANCELLED`, через 1–2 сек остатки товаров восстанавливаются.

### 2.4. Сообщение в RabbitMQ (опционально)
1. Остановить consumer: `docker compose -f docker-compose.demo.yml stop product-service`
2. Создать заказ (п. 2.2) — сообщение останется в очереди.
3. Открыть `http://localhost:15672` (`guest` / `guest`) → **Queues and Streams** → `q.orders.events` → **Get messages**: Ack Mode `Nack message requeue true`, Messages `1` → **Get Message(s)**.
4. Запустить consumer: `docker compose -f docker-compose.demo.yml start product-service` — остаток уменьшится, очередь станет `0`.

## 3. Графики и сервисы

* **Grafana:** `http://localhost:3000` (`admin` / `admin-dev-only`) → Dashboard `Strawberries Golden Signals` (`http://localhost:3000/d/strawberries-golden-signals`). Панель Loki в demo-режиме не используется.
* **Prometheus:** `http://localhost:9090/targets` — `gateway-service`, `product-service`, `order-service` должны быть `UP`.
* **RabbitMQ:** `http://localhost:15672` (`guest` / `guest`) — очередь `q.orders.events`, exchange `orders.events`.
* **Keycloak:** `http://localhost:8180` (`admin` / `admin-dev-only`).

## 4. Демонстрация CI/CD

1. Убедиться, что коммит с `DemoController.java` отправлен в GitHub:
   ```bash
   git push origin master
   ```
2. Изменить файл
   `service/gateway-service/src/main/java/org/strawberries/gatewayservice/web/DemoController.java`:
   строку `"version", "v2"` заменить, например, на `"version", "v3"`.
3. Закоммитить и отправить:
   ```bash
   git add service/gateway-service/src/main/java/org/strawberries/gatewayservice/web/DemoController.java
   git commit -m "demo: update /demo version"
   git push origin master
   ```
4. До сборки `GET http://localhost:8080/demo` возвращает старую версию (`v2` или `404`).
5. Jenkins (`http://localhost:8088`) → `strawberries-deploy` → **Build Now**.
   Показать зелёные стадии: Checkout → Prepare → Build images → Deploy → Verify.
6. После сборки `GET http://localhost:8080/demo` возвращает новый JSON с `"version": "v3"` — изменение доехало через CI/CD.
