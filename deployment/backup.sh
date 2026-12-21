#!/bin/bash
# Daily database backup, kept for 14 days. Runs as root, which signs in to MySQL through its socket.
set -euo pipefail
umask 077
dir=/var/backups/homeguard
mkdir -p "$dir"
file="$dir/homeguard-$(date +%F).sql.gz"
mysqldump --single-transaction --no-tablespaces homeguard | gzip > "$file.part"
mv "$file.part" "$file"
find "$dir" -name 'homeguard-*.sql.gz' -mtime +14 -delete
