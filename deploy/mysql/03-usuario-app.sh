#!/bin/bash
# Crea el usuario de la aplicación con el mínimo privilegio (sin DROP, ALTER ni CREATE):
# la API solo lee y escribe datos; el esquema lo administra el DBA con root.
set -e
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE USER IF NOT EXISTS 'vitalis_app'@'%' IDENTIFIED BY '${APP_DB_PASSWORD}';
GRANT SELECT, INSERT, UPDATE, DELETE ON vitalis_citas.* TO 'vitalis_app'@'%';
FLUSH PRIVILEGES;
SQL
echo "Usuario vitalis_app creado con SELECT, INSERT, UPDATE, DELETE sobre vitalis_citas"
