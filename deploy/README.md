# Despliegue de Vitalis Citas

Plan de despliegue de producción. Todo corre con **Docker Compose** en un servidor Linux.
Se usó Ubuntu en WSL 2 con Docker Engine 27.

## Arquitectura

```
Navegador ──HTTPS──► Cloudflare Tunnel ──HTTP──► nginx (web:80, puerto 8095 del servidor)
                                                  ├── /        → Angular compilado (archivos estáticos)
                                                  └── /api/*   → Spring Boot (api:8080, red interna)
                                                                   └── JDBC → MySQL 8.0 (db:3306, red interna)
```

| Servicio | Imagen | Se construye con | Expuesto |
|---|---|---|---|
| `web` | `vitalis-citas-web:1.0.0` (nginx 1.27) | `ng build --configuration production` | Puerto 8095 |
| `api` | `vitalis-citas-api:1.0.0` (JRE 21) | `mvn package` | Solo red interna |
| `db` | `mysql:8.0` | Esquema y datos demo de `docs/` | Solo red interna |
| `tunel` | `cloudflare/cloudflared` | (opcional) | URL `https://*.trycloudflare.com` |

## Requisitos del servidor

- Docker Engine 24 o superior con Compose v2.
- 2 vCPU, 2 GB de RAM y 5 GB de disco.
- Salida a internet para descargar las imágenes y para el túnel.

## Pasos

```bash
cd deploy
cp .env.example .env                # completar con claves propias:
openssl rand -hex 16                # DB_ROOT_PASSWORD y APP_DB_PASSWORD
openssl rand -base64 48             # JWT_SECRET
docker compose up -d --build        # compila con Maven y Angular, y levanta db → api → web
docker compose ps                   # los tres en estado "healthy"
docker compose --profile tunel up -d tunel
docker compose logs tunel | grep trycloudflare   # URL pública con HTTPS
```

La primera vez, MySQL ejecuta tres scripts en orden:
1. `01-esquema.sql` crea el esquema.
2. `02-datos-demo.sql` carga los datos de demostración.
3. `03-usuario-app.sh` crea el usuario de la aplicación.

## Configuración de seguridad

- **Usuario de base de datos con mínimo privilegio.** La API se conecta como `vitalis_app` y solo tiene `SELECT`, `INSERT`, `UPDATE` y `DELETE`. Nunca usa `root`.
- **Secretos en variables de entorno.** Van en `.env`, que no se sube a GitHub. `JWT_SECRET` reemplaza la clave de desarrollo de `application.properties`.
- **Solo nginx queda expuesto.** La API y MySQL no publican puertos.
- **Mismo origen.** nginx sirve el frontend y reenvía `/api`, así que no hace falta CORS. Además conserva `X-Forwarded-Proto` para que Spring reconozca el HTTPS del túnel.
- **Cabeceras de seguridad** definidas en `cabeceras-seguridad.conf`:
  - Content-Security-Policy, con un hash para el único script en línea de Angular
  - Strict-Transport-Security
  - Permissions-Policy
  - Cross-Origin-Opener-Policy, Cross-Origin-Embedder-Policy y Cross-Origin-Resource-Policy
  - X-Frame-Options y X-Content-Type-Options
- **Contenedores sin privilegios.** La API corre con el usuario `vitalis`, no con root, y cada servicio tiene un *healthcheck*.

## Respaldo y restauración

```bash
# respaldo diario (cron del servidor, 02:00), retiene 7 días
0 2 * * * cd /opt/vitalis/deploy && docker compose exec -T -e DB_PASSWORD=$DB_ROOT_PASSWORD \
          -e BACKUP_DIR=/var/lib/mysql-backups db bash /backup/backup-vitalis.sh
# restaurar en una base de prueba para verificar el respaldo
DB_PASSWORD=... ./backup/restaurar-vitalis.sh backups/vitalis_citas_AAAAMMDD_HHMMSS.sql.gz vitalis_citas_restore
```

Cómo funciona `backup-vitalis.sh`:
- Usa `mysqldump --single-transaction`, que hace una copia consistente sin bloquear la aplicación.
- Comprime el volcado con gzip.
- Guarda un hash SHA-256 para verificar el archivo.
- Borra los respaldos más antiguos que el periodo de retención.

## Actualizar una nueva versión

```bash
git pull
docker compose up -d --build api web   # la base de datos y su volumen no se tocan
```
