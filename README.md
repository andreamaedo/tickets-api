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
| 1 | POST | `/api/tickets` | Generar ticket (queda `RESERVADO` si no se envía estado) |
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

## Despliegue en AWS EC2

1. Crear una instancia **EC2** en AWS Academy (Amazon Linux 2023 o Ubuntu) y abrir en el **Security Group** los puertos **22** (SSH) y **8080** (TCP).
2. Conectarse por SSH a la instancia e instalar Docker y Git:

```bash
sudo dnf update -y
sudo dnf install -y docker git
sudo systemctl enable --now docker
sudo usermod -aG docker ec2-user
```

*(Cerrar sesión y volver a entrar para aplicar el permiso de Docker).*

3. Clonar el repo, crear el `.env` con las credenciales activas del laboratorio y levantar el contenedor:

```bash
git clone [https://github.com/andreamaedo/tickets-api.git](https://github.com/andreamaedo/tickets-api.git)
cd tickets-api
cp .env.example .env
nano .env
docker build -t tickets-api .
docker run -d --name tickets-api -p 8080:8080 --env-file .env --restart unless-stopped tickets-api
```

## Configuración de AWS API Gateway

1. En **API Gateway**, crear una nueva **HTTP API** (`tickets-api-gateway`).
2. Agregar las rutas apuntando como integración HTTP a la IP pública de la EC2 (`http://<IP-EC2>:8080`):
   * `POST /api/tickets`
   * `GET /api/tickets`
   * `POST /api/tickets/{id}/s3`
   * `GET /api/tickets/descargar`
   * `PUT /api/tickets/{id}`
   * `DELETE /api/tickets/{id}`
   * `GET /api/tickets/estadisticas`
3. Ir a **Authorization > Manage authorizers > Create**, elegir tipo **JWT** y completar:
   * **Identity source:** `$request.header.Authorization`
   * **Issuer URL:** `https://login.microsoftonline.com/<TENANT-ID>/v2.0`
   * **Audience:** `<CLIENT-ID>` (debe coincidir con el `aud` del token en `https://jwt.ms`)
4. En **Attach authorizers to routes**, asociar este autorizador JWT a todas las rutas creadas y copiar la **Invoke URL** desde **Stages**.

## Pruebas unitarias y Postman

Para ejecutar la prueba unitaria que verifica que los tickets nuevos quedan en estado `RESERVADO` por defecto:

```bash
mvn test
```

Para las pruebas en Postman, importa `tickets-api.postman_collection.json`, pega la **Invoke URL** del API Gateway en la variable `baseUrl`, completa las variables de Azure AD y obtén el token en la pestaña **Authorization** de la colección.
