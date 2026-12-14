# Tickets API – Sistema de Gestión de Reservas de Eventos (S8: colas RabbitMQ)

Backend Spring Boot securitizado con **Spring Security + JWT de Azure AD (2 roles)**, publicado detrás de **AWS API Gateway**, que guarda los tickets en **AWS S3**, envía cada ticket a **RabbitMQ** y guarda lo procesado en **Oracle Cloud**. Todo corre con **Docker** en una **EC2**.

## Arquitectura

```
Postman ──(token JWT)──> AWS API Gateway (autorizador JWT Azure AD)
                              │
                              ▼
          EC2 (IP elástica) ─ docker compose
          ├─ tickets-api :8080  (Spring Security: JWT + roles)
          │     │  PRODUCTOR                         CONSUMIDOR (POST /api/cola/procesar)
          │     ▼                                         │
          └─ rabbitmq :5672 / :15672                      │
                tickets.exchange ──> COLA 1 tickets.cola1 ┘──> Oracle Cloud: tabla TICKETS_PROCESADOS
                        (falla) ──> tickets.dlx ──> COLA 2 tickets.cola2.errores
                              │
                              ▼
                          Bucket S3 (tickets/{evento}/{usuario}/ticket-{id}.txt)
```

### Cómo funcionan las 2 colas

1. Al **generar, modificar o eliminar** un ticket, el productor (`TicketProducer`) publica un mensaje JSON en la **cola 1** y espera la confirmación de RabbitMQ.
2. Si la publicación falla, el ticket se envía a la **cola 2** (`tickets.cola2.errores`) con el motivo en el header `x-motivo-error`.
3. El endpoint `POST /api/cola/procesar` (`TicketConsumer`) saca los mensajes de la cola 1 y los guarda en Oracle (tabla nueva `TICKETS_PROCESADOS`). Cada mensaje se intenta 3 veces; si sigue fallando se rechaza y RabbitMQ lo mueve solo a la cola 2 mediante el **Dead Letter Exchange** (`tickets.dlx`).
4. Para demostrar la cola 2 se genera un ticket con `"simularError": true`.

## Roles (App roles de Azure AD, claim `roles`)

| Rol | Puede usar |
|-----|-----------|
| `Tickets.Descarga` | solo `GET /api/tickets/descargar` |
| `Tickets.Admin` | todos los demás endpoints |

Sin token → **401**. Token válido con el rol equivocado → **403**.

## Endpoints

| # | Método | Ruta | Rol | Qué hace |
|---|--------|------|-----|----------|
| 1 | POST | `/api/tickets` | Admin | Generar ticket (y enviarlo a la cola 1) |
| – | GET | `/api/tickets?usuario=&evento=` | Admin | Listar tickets (apoyo) |
| 2 | POST | `/api/tickets/{id}/s3` | Admin | Subir ticket a S3 |
| 3 | GET | `/api/tickets/descargar?usuario=` o `?evento=` | Descarga | Descargar tickets (zip) desde S3 |
| 4 | PUT | `/api/tickets/{id}` | Admin | Modificar ticket (y avisar a la cola 1) |
| 5 | DELETE | `/api/tickets/{id}` | Admin | Eliminar ticket (BD y S3, y avisar a la cola 1) |
| 6 | GET | `/api/tickets/estadisticas?evento=` | Admin | Estadísticas de ventas y reservas |
| 7 | POST | `/api/cola/procesar?max=50` | Admin | Consumir la cola 1 y guardar en Oracle |
| – | GET | `/api/cola/estado` | Admin | Mensajes en cola 1 y cola 2 |
| – | GET | `/api/cola/procesados` | Admin | Ver lo guardado en `TICKETS_PROCESADOS` |
| – | GET | `/actuator/health` | Admin | Estado de la app, RabbitMQ y Oracle |

## Variables de entorno

Copia `.env.example` como `.env` y completa: credenciales de AWS Academy, `S3_BUCKET`, `AZURE_ISSUER_URI`, `AZURE_AUDIENCE`, usuario de RabbitMQ y conexión a Oracle (`DB_URL`, `DB_USER`, `DB_PASSWORD`). Si no defines `DB_URL`, la app usa H2 en memoria (solo para probar en local).

## Ejecutar con Docker

```bash
docker compose up -d --build
docker compose ps
docker logs -f tickets-api
```

Consola de RabbitMQ: `http://<IP-EC2>:15672` (usuario y clave de `RABBITMQ_USER` / `RABBITMQ_PASS`).

## Postman

Importa `tickets-api.postman_collection.json`, completa las variables y pide un token en la pestaña **Authorization** de la colección (rol Admin) y otro en la carpeta **Rol Descarga**.
