#!/bin/sh
# Creates one role and one schema per service database owner.
# The postgres superuser is for administration of this local instance only.
# Application services must not use it.

set -eu

require_password() {
  name="$1"
  value="$2"
  if [ -z "$value" ]; then
    echo "missing password for ${name}" >&2
    exit 1
  fi
  case "$value" in
    *[!A-Za-z0-9_]*)
      echo "password for ${name} must contain only letters, digits, and underscores" >&2
      exit 1
      ;;
  esac
}

create_owner() {
  user="$1"
  schema="$2"
  password="$3"
  require_password "$user" "$password"
  psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
    -c "CREATE USER ${user} WITH PASSWORD '${password}'" \
    -c "CREATE SCHEMA ${schema} AUTHORIZATION ${user}" \
    -c "GRANT CONNECT ON DATABASE ${POSTGRES_DB} TO ${user}"
}

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" \
  -c "REVOKE ALL ON DATABASE ${POSTGRES_DB} FROM PUBLIC" \
  -c "REVOKE CREATE ON SCHEMA public FROM PUBLIC"

create_owner orders_app orders "$ORDERS_DB_PASSWORD"
create_owner payments_app payments "$PAYMENTS_DB_PASSWORD"
create_owner inventory_app inventory "$INVENTORY_DB_PASSWORD"
create_owner notifications_app notifications "$NOTIFICATIONS_DB_PASSWORD"
create_owner monitoring_app monitoring "$MONITORING_DB_PASSWORD"
create_owner telemetry_app telemetry "$TELEMETRY_DB_PASSWORD"
create_owner incidents_app incidents "$INCIDENTS_DB_PASSWORD"
create_owner recovery_app recovery "$RECOVERY_DB_PASSWORD"
create_owner oncall_app oncall "$ONCALL_DB_PASSWORD"
