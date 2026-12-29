#!/bin/bash
(
set -eu
# Restrict passwords to safe characters for this initialization script.
for password in "$APP_DB_PASSWORD" "$READER_DB_PASSWORD"; do
  [[ "$password" =~ ^[a-zA-Z0-9_]{24,128}$ ]] || { echo "Use setup script to generate safe database secrets." >&2; exit 1; }
done
MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql --protocol=socket -uroot <<SQL
CREATE USER 'sqlagent_app'@'%' IDENTIFIED BY '$APP_DB_PASSWORD';
GRANT SELECT, INSERT, UPDATE, DELETE ON sqlagent_db.* TO 'sqlagent_app'@'%';
CREATE USER 'sqlagent_reader'@'%' IDENTIFIED BY '$READER_DB_PASSWORD';
GRANT SELECT ON company_db.departments TO 'sqlagent_reader'@'%';
GRANT SELECT ON company_db.employees TO 'sqlagent_reader'@'%';
GRANT SELECT ON company_db.projects TO 'sqlagent_reader'@'%';
GRANT SELECT ON company_db.employee_projects TO 'sqlagent_reader'@'%';
SQL

)
