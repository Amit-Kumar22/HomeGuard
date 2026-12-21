# Security

> Approved design. Features are built phase by phase; the README lists what exists today.

## Security

- BCrypt (cost 12). Access tokens last 15 minutes. Refresh tokens last 30 days, are stored hashed and rotate on use; reuse revokes the whole token family.
- Tokens on the phone live only in SecureStore.
- One household guard is used by every service, with isolation tests for every endpoint.
- Invitation codes are random, hashed, expiring and revocable.
- Rate limits run in both Nginx and the app for auth and invitations.
- Secrets live in a root-owned environment file on the VPS. Git holds only `.env.example`; the APK holds no secrets.
- MySQL and Spring Boot listen on localhost only. The app runs as its own non-root user.

## Implementation notes

- A refresh token may be retried for 60 seconds after rotation, because a phone can lose the reply. Later reuse ends that session.
- Password reset codes have 6 digits, last 15 minutes, allow 5 guesses and are stored with BCrypt. A reset signs out every device.
- App rate limits are in memory, so they restart with the server and assume a single instance.
- The proxy must overwrite `X-Forwarded-For`, otherwise clients could fake their address to avoid rate limits.
