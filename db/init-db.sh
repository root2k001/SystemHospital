#!/bin/bash
set -euo pipefail

SQLCMD="/opt/mssql-tools18/bin/sqlcmd"
SERVER="sqlserver"
SA_PASSWORD="${MSSQL_SA_PASSWORD:?MSSQL_SA_PASSWORD is required}"
DB_NAME="${DB_NAME:-SystemHospital}"
DB_USER="${DB_USER:-hospital_app}"
DB_PASSWORD="${DB_PASSWORD:?DB_PASSWORD is required}"

echo "Waiting for SQL Server..."
for i in $(seq 1 30); do
  if "$SQLCMD" -S "$SERVER" -U sa -P "$SA_PASSWORD" -C -Q "SELECT 1" >/dev/null 2>&1; then
    break
  fi
  if [ "$i" -eq 30 ]; then
    echo "SQL Server did not become ready in time."
    exit 1
  fi
  sleep 2
done

echo "Applying schema..."
"$SQLCMD" -S "$SERVER" -U sa -P "$SA_PASSWORD" -C -I -i /scripts/schema.sql

echo "Creating least-privilege application login..."
"$SQLCMD" -S "$SERVER" -U sa -P "$SA_PASSWORD" -C -I -Q "
IF NOT EXISTS (SELECT 1 FROM sys.server_principals WHERE name = N'${DB_USER}')
BEGIN
    CREATE LOGIN [${DB_USER}] WITH PASSWORD = N'${DB_PASSWORD}', CHECK_POLICY = ON, DEFAULT_DATABASE = [${DB_NAME}];
END
ELSE
BEGIN
    ALTER LOGIN [${DB_USER}] WITH PASSWORD = N'${DB_PASSWORD}';
END
"
"$SQLCMD" -S "$SERVER" -U sa -P "$SA_PASSWORD" -C -I -d "$DB_NAME" -Q "
IF NOT EXISTS (SELECT 1 FROM sys.database_principals WHERE name = N'${DB_USER}')
BEGIN
    CREATE USER [${DB_USER}] FOR LOGIN [${DB_USER}];
END
ALTER ROLE db_datareader ADD MEMBER [${DB_USER}];
ALTER ROLE db_datawriter ADD MEMBER [${DB_USER}];
"

echo "Database initialization complete."
