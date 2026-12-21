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

## Mobile app

Needs Node 24 and the Android SDK. Expo Go does not work, because the app uses its own native build.

```sh
cd homeguard-mobile
cp .env.example .env.local   # set API_URL
npm install
npx expo run:android
```

For family alerts, put `google-services.json` in `homeguard-mobile/` and set `FIREBASE_CREDENTIALS` in the backend's `.env`. Neither file may be committed.
