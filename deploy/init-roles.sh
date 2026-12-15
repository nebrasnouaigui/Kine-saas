#!/bin/sh
# Crée le rôle applicatif distinct du propriétaire du schéma (journal d'audit en ajout seul, ADR-006).
set -e
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<SQL
CREATE ROLE kine_app LOGIN PASSWORD '${KINE_DB_APP_PASSWORD}';
GRANT CONNECT ON DATABASE ${POSTGRES_DB} TO kine_app;
GRANT USAGE ON SCHEMA public TO kine_app;
SQL
