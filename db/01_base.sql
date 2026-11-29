-- Ejecutar como superusuario sobre la base "postgres".
-- La contraseña del rol se pasa como variable para que no quede en el repositorio:
--   psql -U postgres -d postgres -v clave_app='...' -f 01_base.sql

CREATE ROLE tecnm_app LOGIN PASSWORD :'clave_app';
CREATE DATABASE tecnm OWNER tecnm_app ENCODING 'UTF8' TEMPLATE template0;
REVOKE ALL ON DATABASE tecnm FROM PUBLIC;
