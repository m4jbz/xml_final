-- Ejecutar como tecnm_app sobre la base "tecnm".
--   psql -U tecnm_app -d tecnm -f 02_esquema.sql

CREATE EXTENSION IF NOT EXISTS pgcrypto;

CREATE SCHEMA escolar;
CREATE SCHEMA finanzas;
CREATE SCHEMA seguridad;
CREATE SCHEMA uddi;

-- =====================================================================
-- Control escolar
-- =====================================================================

CREATE TABLE escolar.carrera (
    clave   VARCHAR(10)  PRIMARY KEY,
    nombre  VARCHAR(120) NOT NULL
);

CREATE TABLE escolar.alumno (
    numero_control    VARCHAR(9)   PRIMARY KEY
                      CHECK (numero_control ~ '^[0-9]{2}67[0-9]{4}$'),
    apellido_paterno  VARCHAR(60)  NOT NULL,
    apellido_materno  VARCHAR(60),
    nombre            VARCHAR(80)  NOT NULL,
    domicilio         VARCHAR(200) NOT NULL,
    telefono          CHAR(10)     NOT NULL CHECK (telefono ~ '^[0-9]{10}$'),
    clave_carrera     VARCHAR(10)  NOT NULL REFERENCES escolar.carrera (clave),
    semestre          SMALLINT     NOT NULL CHECK (semestre BETWEEN 1 AND 12),
    fecha_registro    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE escolar.materia (
    clave     VARCHAR(10)  PRIMARY KEY,
    nombre    VARCHAR(120) NOT NULL,
    creditos  SMALLINT     NOT NULL CHECK (creditos > 0)
);

CREATE TABLE escolar.historial (
    id              SERIAL       PRIMARY KEY,
    numero_control  VARCHAR(9)   NOT NULL REFERENCES escolar.alumno (numero_control),
    clave_materia   VARCHAR(10)  NOT NULL REFERENCES escolar.materia (clave),
    periodo         VARCHAR(12)  NOT NULL,
    calificacion    NUMERIC(5,2) NOT NULL CHECK (calificacion BETWEEN 0 AND 100),
    UNIQUE (numero_control, clave_materia, periodo)
);

-- =====================================================================
-- Finanzas
-- =====================================================================

CREATE TABLE finanzas.adeudo (
    id                 SERIAL        PRIMARY KEY,
    numero_control     VARCHAR(9)    NOT NULL REFERENCES escolar.alumno (numero_control),
    concepto           VARCHAR(120)  NOT NULL,
    monto              NUMERIC(10,2) NOT NULL CHECK (monto > 0),
    fecha_vencimiento  DATE          NOT NULL,
    pagado             BOOLEAN       NOT NULL DEFAULT false
);

CREATE SEQUENCE finanzas.folio_seq;

CREATE TABLE finanzas.comprobante (
    folio                  VARCHAR(20)   PRIMARY KEY,
    numero_control         VARCHAR(9)    NOT NULL REFERENCES escolar.alumno (numero_control),
    fecha_emision          TIMESTAMPTZ   NOT NULL DEFAULT now(),
    fecha_limite_pago      DATE          NOT NULL,
    materias_seleccionadas INTEGER       NOT NULL,
    porcentaje_beca        NUMERIC(6,2)  NOT NULL,
    promedio               NUMERIC(5,2),
    cuota_base             NUMERIC(10,2) NOT NULL,
    materias_extra         INTEGER       NOT NULL,
    costo_materias_extra   NUMERIC(10,2) NOT NULL,
    descuento_beca         NUMERIC(10,2) NOT NULL,
    adeudos_pendientes     NUMERIC(10,2) NOT NULL,
    total                  NUMERIC(10,2) NOT NULL,
    estatus                VARCHAR(15)   NOT NULL
                           CHECK (estatus IN ('Autorizado', 'No autorizado', 'En Proceso')),
    motivo                 VARCHAR(300)  NOT NULL
);

-- =====================================================================
-- Seguridad
-- =====================================================================

CREATE TABLE seguridad.credencial (
    usuario       VARCHAR(30)  PRIMARY KEY,
    clave_hash    TEXT         NOT NULL,
    departamento  VARCHAR(80)  NOT NULL,
    activo        BOOLEAN      NOT NULL DEFAULT true
);

CREATE TABLE seguridad.token (
    token    VARCHAR(64)  PRIMARY KEY,
    usuario  VARCHAR(30)  NOT NULL REFERENCES seguridad.credencial (usuario),
    emitido  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    expira   TIMESTAMPTZ  NOT NULL
);

-- =====================================================================
-- Catálogo UDDI (modelo de datos de UDDI v3 simplificado)
-- =====================================================================

-- Páginas blancas
CREATE TABLE uddi.business_entity (
    entity_key          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre_departamento VARCHAR(120) NOT NULL,
    contacto_nombre     VARCHAR(120) NOT NULL,
    contacto_correo     VARCHAR(120) NOT NULL,
    contacto_telefono   VARCHAR(20)  NOT NULL,
    descripcion         VARCHAR(400) NOT NULL
);

CREATE TABLE uddi.business_service (
    service_key  UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    entity_key   UUID         NOT NULL REFERENCES uddi.business_entity (entity_key),
    nombre       VARCHAR(120) NOT NULL UNIQUE,
    descripcion  VARCHAR(400) NOT NULL
);

-- Páginas amarillas: un servicio puede clasificarse en varias categorías,
-- como el categoryBag de UDDI.
CREATE TABLE uddi.servicio_categoria (
    service_key  UUID        NOT NULL REFERENCES uddi.business_service (service_key),
    categoria    VARCHAR(60) NOT NULL,
    PRIMARY KEY (service_key, categoria)
);

-- Páginas verdes
CREATE TABLE uddi.binding_template (
    binding_key     UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    service_key     UUID         NOT NULL REFERENCES uddi.business_service (service_key),
    url_wsdl        VARCHAR(300) NOT NULL,
    version         VARCHAR(20)  NOT NULL,
    activo          BOOLEAN      NOT NULL DEFAULT false,
    fecha_registro  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    UNIQUE (service_key, url_wsdl)
);

-- Solo un binding vigente por servicio: es el que reciben los clientes.
CREATE UNIQUE INDEX binding_activo_unico
    ON uddi.binding_template (service_key) WHERE activo;
