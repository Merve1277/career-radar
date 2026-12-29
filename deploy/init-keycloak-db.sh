#!/bin/sh
set -eu
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
  -v app_password="$APP_DB_PASSWORD" -v kc_password="$KC_DB_PASSWORD" <<'SQL'
CREATE USER careerradar WITH PASSWORD :'app_password';
CREATE DATABASE careerradar OWNER careerradar;
CREATE USER keycloak WITH PASSWORD :'kc_password';
CREATE DATABASE keycloak OWNER keycloak;
SQL
