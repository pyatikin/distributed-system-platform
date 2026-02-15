
## Сценарии

Сценарий выбирается переменной окружения `SCENARIO` (1, 2 или 3).

### Сценарий 1 — At-most-once

ServiceA отправляет сообщение один раз без проверки ошибок. При сбое сети сообщение теряется.

- ServiceA: `sendAtMostOnce()` — один вызов, исключения игнорируются
- ServiceB: всегда инкрементирует счётчик
- Гарантия: **0 или 1 доставка**

### Сценарий 2 — At-least-once

ServiceA отправляет сообщение с повторными попытками (до 3 retry с интервалом 1 с). При сбое сообщение может быть доставлено повторно.

- ServiceA: `sendAtLeastOnce()` — retry при ошибке или таймауте
- ServiceB: всегда инкрементирует счётчик (даже при повторной доставке)
- Гарантия: **1 или более доставок**, возможны дубликаты

### Сценарий 3 — Exactly-once processing

ServiceA отправляет с retry (как сценарий 2). ServiceB проверяет `message_id` по `ConcurrentHashMap` — если уже обработано, возвращает OK без повторной обработки.

- ServiceA: `sendAtLeastOnce()` — retry с тем же `message_id`
- ServiceB: проверяет идемпотентность, инкрементирует счётчик только при первой обработке
- Гарантия: **1+ доставок, строго 1 обработка**

## Запуск

### 1. Запустить платформу (из корня проекта)

```bash
docker compose up -d
```

### 2. Запустить сервисы (из папки DeliveryTask)

```bash
cd DeliveryTask

# Сценарий 1 (at-most-once):
SCENARIO=1 docker compose up -d --build

# Сценарий 2 (at-least-once):
SCENARIO=2 docker compose up -d --build

# Сценарий 3 (exactly-once):
SCENARIO=3 docker compose up -d --build
```

### 3. Запустить генерацию трафика

```bash
curl -X POST http://localhost:5050/api/traffic/start \
  -H "Content-Type: application/json" \
  -d '{"targetUrl":"http://service-a:8080/api/message","rps":5,"durationSeconds":120}'
```

### 4. Включить сетевые сбои

```bash
curl -X POST http://localhost:5050/api/failures/network/delay \
  -H "Content-Type: application/json" \
  -d '{"containerName":"service-b","delayMs":15000,"durationSeconds":60,"jitterMs":100}'
```

## Ожидаемые результаты

| Метрика | Сценарий 1 | Сценарий 2 | Сценарий 3 |
|---------|-----------|-----------|-----------|
| Потери | Есть | Меньше | Меньше |
| Дубликаты | 0 | Есть | **0** |
| Гарантия | at-most-once | at-least-once | exactly-once processing |

## Смена сценария

```bash
cd DeliveryTask
docker compose down
SCENARIO=2 docker compose up -d
```

Для чистых метрик между сценариями перезапустите платформу:

```bash
cd ..
docker compose down -v
docker compose up -d
cd DeliveryTask
SCENARIO=1 docker compose up -d
```
