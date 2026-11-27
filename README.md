# Tickets API – Sistema de Gestión de Reservas de Eventos

Backend Spring Boot securitizado con **Spring Security + JWT de Azure AD**, publicado detrás de **AWS API Gateway**, que guarda los tickets en **AWS S3** y corre en **Docker** sobre una **EC2**.

## Arquitectura

```
Postman ──(token JWT)──> AWS API Gateway (autorizador JWT Azure AD)
                              │
                              ▼
                 EC2 (IP elástica) : 8080
                 └─ contenedor Docker: tickets-api (Spring Security valida el JWT)
                              │
                              ▼
                          Bucket S3 (tickets/{evento}/{usuario}/ticket-{id}.txt)
```

El token lo emite Azure AD y se valida **dos veces**: en el API Gateway y en Spring Boot.

## Endpoints

| # | Método | Ruta | Qué hace |
|---|--------|------|----------|
| 1 | POST | `/api/tickets` | Generar ticket |
| – | GET | `/api/tickets?usuario=&evento=` | Listar tickets (apoyo) |
| 2 | POST | `/api/tickets/{id}/s3` | Subir ticket a S3 |
| 3 | GET | `/api/tickets/descargar?usuario=` o `?evento=` | Descargar tickets (zip) desde S3 |
| 4 | PUT | `/api/tickets/{id}` | Modificar detalles del ticket |
| 5 | DELETE | `/api/tickets/{id}` | Eliminar ticket (BD y S3) |
| 6 | GET | `/api/tickets/estadisticas?evento=` | Estadísticas de ventas y reservas |

Todos requieren el header `Authorization: Bearer <token>`. Sin token responden **401**.

## Variables de entorno

Copia `.env.example` como `.env` y completa: credenciales de AWS Academy, `S3_BUCKET`, `AZURE_ISSUER_URI` y `AZURE_AUDIENCE`.

## Ejecutar con Docker

```bash
docker build -t tickets-api .
docker run -d --name tickets-api -p 8080:8080 --env-file .env tickets-api
docker logs -f tickets-api
```

## Postman

Importa `tickets-api.postman_collection.json`, completa las variables de la colección y obtén el token en la pestaña **Authorization** de la colección.
