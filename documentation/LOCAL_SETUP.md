# Local setup

Needs Java 21 and Docker.

```sh
cd homeguard-backend
cp .env.example .env        # fill in passwords and JWT_SECRET
docker compose up -d --wait # MySQL 8.4 on 127.0.0.1:3320
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

- Health: http://localhost:8085/actuator/health
- API docs: http://localhost:8085/swagger-ui.html (only when `API_DOCS_ENABLED=true`)

`.env` is read only by the `local` profile, so tests never see your real secrets.
