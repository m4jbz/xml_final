-- Ejecutar como tecnm_app sobre la base "tecnm".
-- "host" es la IP o nombre con el que los clientes llegan a Tomcat; se usa en las páginas verdes:
--   psql -U tecnm_app -d tecnm -v host=192.168.1.65 -f 03_datos.sql

-- =====================================================================
-- Control escolar
-- =====================================================================

INSERT INTO escolar.carrera (clave, nombre) VALUES
    ('ISC',  'Ingeniería en Sistemas Computacionales'),
    ('IGE',  'Ingeniería en Gestión Empresarial'),
    ('IIND', 'Ingeniería Industrial'),
    ('ITIC', 'Ingeniería en Tecnologías de la Información y Comunicaciones'),
    ('CP',   'Contador Público'),
    ('LA',   'Licenciatura en Administración');

INSERT INTO escolar.materia (clave, nombre, creditos) VALUES
    ('ACF-0901', 'Cálculo Diferencial', 5),
    ('ACF-0902', 'Cálculo Integral', 5),
    ('ACF-0903', 'Álgebra Lineal', 5),
    ('ACA-0907', 'Taller de Ética', 4),
    ('ACC-0906', 'Fundamentos de Investigación', 4),
    ('AED-1285', 'Fundamentos de Programación', 5),
    ('AED-1286', 'Programación Orientada a Objetos', 5),
    ('AED-1026', 'Estructura de Datos', 5),
    ('SCD-1027', 'Tópicos Avanzados de Programación', 5),
    ('AEF-1031', 'Fundamentos de Base de Datos', 5),
    ('SCA-1026', 'Taller de Sistemas Operativos', 4),
    ('SCD-1015', 'Lenguajes y Autómatas I', 5),
    ('AEC-1008', 'Contabilidad Financiera', 4),
    ('AEB-1011', 'Desarrollo Sustentable', 5);

-- Alumnos ficticios. Cada uno cubre un caso del cálculo de reinscripción.
INSERT INTO escolar.alumno
    (numero_control, apellido_paterno, apellido_materno, nombre, domicilio, telefono, clave_carrera, semestre)
VALUES
    ('22670101', 'Ramírez',  'Torres',  'Ana Lucía',     'Calle Morelos 14, Col. Centro, Iguala, Gro.',          '7331234501', 'ISC',  7),
    ('22670102', 'Bello',    'Castro',  'Luis Fernando', 'Av. Bandera Nacional 220, Col. Juárez, Iguala, Gro.',  '7331234502', 'ISC',  7),
    ('23670215', 'Mendoza',  'Ruiz',    'Karla',         'Calle Hidalgo 31, Col. Centro, Iguala, Gro.',          '7331234503', 'IGE',  5),
    ('23670230', 'Ocampo',   'Salgado', 'Jorge',         'Calle Guerrero 8, Col. Tomatal, Iguala, Gro.',         '7331234504', 'IIND', 5),
    ('24670310', 'Vázquez',  'Román',   'Daniela',       'Calle Altamirano 77, Col. Centro, Iguala, Gro.',       '7331234505', 'ITIC', 3),
    ('24670322', 'Flores',   'Adame',   'Miguel Ángel',  'Calle Reforma 5, Col. Burócratas, Iguala, Gro.',       '7331234506', 'CP',   3),
    ('21670045', 'Herrera',  'Nava',    'Sofía',         'Periférico Norte 410, Col. Ruffo Figueroa, Iguala, Gro.', '7331234507', 'LA', 9),
    ('25670401', 'Aguilar',  'Pineda',  'Diego',         'Calle Allende 19, Col. Centro, Iguala, Gro.',          '7331234508', 'ISC',  1);

INSERT INTO escolar.historial (numero_control, clave_materia, periodo, calificacion) VALUES
    -- Ana Lucía: promedio 92.00
    ('22670101', 'ACF-0901', 'AGO-DIC 2022', 95), ('22670101', 'AED-1285', 'AGO-DIC 2022', 90),
    ('22670101', 'ACF-0902', 'ENE-JUN 2023', 93), ('22670101', 'AED-1286', 'ENE-JUN 2023', 88),
    ('22670101', 'ACF-0903', 'AGO-DIC 2023', 96), ('22670101', 'AED-1026', 'AGO-DIC 2023', 91),
    ('22670101', 'SCD-1027', 'ENE-JUN 2024', 94), ('22670101', 'AEF-1031', 'ENE-JUN 2024', 89),
    -- Luis Fernando: promedio 78.00, una materia no acreditada
    ('22670102', 'ACF-0901', 'AGO-DIC 2022', 75), ('22670102', 'AED-1285', 'AGO-DIC 2022', 82),
    ('22670102', 'ACF-0902', 'ENE-JUN 2023', 68), ('22670102', 'AED-1286', 'ENE-JUN 2023', 80),
    ('22670102', 'ACF-0903', 'AGO-DIC 2023', 85), ('22670102', 'AED-1026', 'AGO-DIC 2023', 79),
    ('22670102', 'SCD-1027', 'ENE-JUN 2024', 77), ('22670102', 'AEF-1031', 'ENE-JUN 2024', 78),
    -- Karla: promedio 88.00
    ('23670215', 'ACF-0901', 'AGO-DIC 2023', 90), ('23670215', 'ACA-0907', 'AGO-DIC 2023', 85),
    ('23670215', 'AEC-1008', 'ENE-JUN 2024', 88), ('23670215', 'ACC-0906', 'ENE-JUN 2024', 87),
    ('23670215', 'AEB-1011', 'AGO-DIC 2024', 92), ('23670215', 'ACF-0902', 'AGO-DIC 2024', 86),
    -- Jorge: promedio 73.00, una materia no acreditada
    ('23670230', 'ACF-0901', 'AGO-DIC 2023', 72), ('23670230', 'ACA-0907', 'AGO-DIC 2023', 65),
    ('23670230', 'ACF-0902', 'ENE-JUN 2024', 80), ('23670230', 'ACC-0906', 'ENE-JUN 2024', 74),
    ('23670230', 'ACF-0903', 'AGO-DIC 2024', 70), ('23670230', 'AEB-1011', 'AGO-DIC 2024', 77),
    -- Daniela: promedio 94.75
    ('24670310', 'ACF-0901', 'AGO-DIC 2024', 97), ('24670310', 'AED-1285', 'AGO-DIC 2024', 94),
    ('24670310', 'ACF-0902', 'ENE-JUN 2025', 95), ('24670310', 'AED-1286', 'ENE-JUN 2025', 93),
    -- Miguel Ángel: promedio 67.00, dos materias no acreditadas
    ('24670322', 'ACF-0901', 'AGO-DIC 2024', 60), ('24670322', 'AEC-1008', 'AGO-DIC 2024', 71),
    ('24670322', 'ACF-0902', 'ENE-JUN 2025', 55), ('24670322', 'ACA-0907', 'ENE-JUN 2025', 82),
    -- Sofía: promedio 87.00
    ('21670045', 'ACF-0901', 'AGO-DIC 2021', 85), ('21670045', 'ACA-0907', 'AGO-DIC 2021', 88),
    ('21670045', 'AEC-1008', 'ENE-JUN 2022', 90), ('21670045', 'ACC-0906', 'ENE-JUN 2022', 84),
    ('21670045', 'AEB-1011', 'AGO-DIC 2022', 86), ('21670045', 'ACF-0902', 'AGO-DIC 2022', 87),
    ('21670045', 'ACF-0903', 'ENE-JUN 2023', 89), ('21670045', 'AEF-1031', 'ENE-JUN 2023', 91),
    ('21670045', 'AED-1285', 'AGO-DIC 2023', 83), ('21670045', 'SCA-1026', 'AGO-DIC 2023', 87);
    -- Diego: primer semestre, sin historial

-- =====================================================================
-- Finanzas
-- =====================================================================

INSERT INTO finanzas.adeudo (numero_control, concepto, monto, fecha_vencimiento, pagado) VALUES
    -- Pendiente y no vencido: se suma al total
    ('23670215', 'Reposición de credencial', 150.00, DATE '2027-01-15', false),
    -- Pendiente y vencido: impide autorizar
    ('23670230', 'Multa de biblioteca', 120.00, DATE '2026-10-31', false),
    -- Pagado: no afecta
    ('21670045', 'Constancia de estudios', 80.00, DATE '2026-09-30', true);

-- =====================================================================
-- Seguridad
-- =====================================================================

INSERT INTO seguridad.credencial (usuario, clave_hash, departamento) VALUES
    ('escolares', crypt('Escolares2026', gen_salt('bf')), 'Servicios Escolares'),
    ('finanzas',  crypt('Finanzas2026',  gen_salt('bf')), 'Recursos Financieros');

-- =====================================================================
-- Catálogo UDDI
-- =====================================================================

INSERT INTO uddi.business_entity
    (nombre_departamento, contacto_nombre, contacto_correo, contacto_telefono, descripcion)
VALUES
    ('Centro de Cómputo, TecNM campus Iguala',
     'Ing. Laura Medina Ortiz', 'centrocomputo@iguala.example.mx', '7330000100',
     'Administra la infraestructura de servicios web interdepartamentales de control escolar y finanzas.');

INSERT INTO uddi.business_service (entity_key, nombre, descripcion)
SELECT entity_key, s.nombre, s.descripcion
FROM uddi.business_entity,
     (VALUES
        ('ServicioGestionTecNM',
         'Operaciones académicas y financieras: registro de alumnos validado con XSD, cálculo de reinscripción e historial académico.'),
        ('ServicioCatalogoUDDI',
         'Registro y descubrimiento de servicios web: páginas blancas, amarillas y verdes.')
     ) AS s (nombre, descripcion);

INSERT INTO uddi.servicio_categoria (service_key, categoria)
SELECT service_key, c.categoria
FROM uddi.business_service
JOIN (VALUES
        ('ServicioGestionTecNM', 'Control Escolar'),
        ('ServicioGestionTecNM', 'Finanzas'),
        ('ServicioCatalogoUDDI', 'Infraestructura')
     ) AS c (nombre, categoria) USING (nombre);

INSERT INTO uddi.binding_template (service_key, url_wsdl, version, activo)
SELECT service_key, b.url, '1.0', true
FROM uddi.business_service
JOIN (VALUES
        ('ServicioGestionTecNM', 'http://' || :'host' || ':8080/servicio-gestion/ServicioGestionTecNM?wsdl'),
        ('ServicioCatalogoUDDI', 'http://' || :'host' || ':8080/servicio-catalogo/ServicioCatalogoUDDI?wsdl')
     ) AS b (nombre, url) USING (nombre);
