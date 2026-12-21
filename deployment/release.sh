#!/bin/bash
# Installs /tmp/homeguard.jar on the server and goes back to the old version if it does not start.
set -euo pipefail
cd /opt/homeguard
[ -f homeguard.jar ] && cp -p homeguard.jar homeguard.previous.jar
install -o root -g homeguard -m 640 /tmp/homeguard.jar homeguard.jar
systemctl restart homeguard-backend
for _ in $(seq 1 45); do
  if curl -sf http://127.0.0.1:8095/actuator/health > /dev/null; then
    rm /tmp/homeguard.jar
    echo "HomeGuard is up"
    exit 0
  fi
  sleep 1
done
echo "New version did not start:" >&2
journalctl -u homeguard-backend -n 40 --no-pager >&2
if [ -f homeguard.previous.jar ]; then
  cp -p homeguard.previous.jar homeguard.jar
  systemctl restart homeguard-backend
  echo "Went back to the previous version" >&2
fi
exit 1
