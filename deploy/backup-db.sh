#!/usr/bin/env bash
# Respaldo de la base de datos remota (ejecutar en la VM, dentro de deploy/)
set -euo pipefail
FILE="backup_inspectflow_$(date +%Y%m%d_%H%M%S).sql.gz"
docker compose exec -T db pg_dump -U inspectflow inspectflow | gzip > "$FILE"
echo "Respaldo creado: $FILE"
