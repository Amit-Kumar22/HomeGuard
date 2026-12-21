# VPS deployment

> Written for Ubuntu 24.04 with Nginx, MySQL 8 and Java 21 already installed, next to other sites. Every step touches only HomeGuard's own files. First carried out on 21 December 2026.

HomeGuard uses port 8095 on localhost, the system user `homeguard`, the database `homeguard`, and `/opt/homeguard`, `/etc/homeguard`, `/var/backups/homeguard`. `HOST` below is the public hostname. Run everything as root.

## First installation

1. User and folders

```sh
useradd --system --home /opt/homeguard --shell /usr/sbin/nologin homeguard
install -d -o root -g homeguard -m 750 /opt/homeguard /etc/homeguard
```

2. Database. Choose a random password with upper and lower case letters, digits and a symbol; the server's MySQL policy rejects weaker ones.

```sql
CREATE DATABASE homeguard CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'homeguard'@'localhost' IDENTIFIED BY '...';
GRANT ALL PRIVILEGES ON homeguard.* TO 'homeguard'@'localhost';
```

3. `/etc/homeguard/homeguard.env`, owner root, mode 600. Use the names in `homeguard-backend/.env.example` with `SERVER_PORT=8095`, `API_DOCS_ENABLED=false`, port 3306 in `DB_URL`, and new values for every secret. Put quotes around values that contain `&`.

4. Firebase key at `/etc/homeguard/firebase.json`, owner `root:homeguard`, mode 640, and `FIREBASE_CREDENTIALS=/etc/homeguard/firebase.json`.

5. Service: copy `deployment/homeguard-backend.service` to `/etc/systemd/system/`, then `systemctl daemon-reload && systemctl enable homeguard-backend`.

6. Application: copy the JAR to `/tmp/homeguard.jar` and run `deployment/release.sh`.

7. HTTPS. First install only the port-80 block of `deployment/nginx-homeguard.conf`, then:

```sh
mkdir -p /var/www/homeguard-acme
nginx -t && systemctl reload nginx
certbot certonly --webroot -w /var/www/homeguard-acme -d HOST --deploy-hook "systemctl reload nginx"
```

Install the full file, run `nginx -t`, and reload only if it passes.

8. Backups: install `deployment/backup.sh` as `/etc/cron.daily/homeguard-backup`, mode 755. The copies stay on the same server, so download one regularly.

## Updates

```sh
cd homeguard-backend && ./mvnw package
scp target/homeguard-backend-0.0.1-SNAPSHOT.jar root@HOST:/tmp/homeguard.jar
```

Then run `release.sh` on the server. It returns to the previous JAR if the new one does not start. Database migrations are not undone, so take a backup first.

## Checks

- `curl https://HOST/actuator/health` shows `UP`.
- `ss -tlnp | grep 8095` shows only 127.0.0.1.
- Logs: `journalctl -u homeguard-backend`.
