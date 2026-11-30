# Plataforma Distribuida de Servicios Web XML (TecNM)

Proyecto integrador de la Unidad 5 de Programación Cliente Servidor. Implementa un servicio SOAP con
encabezado de autenticación y Faults, un catálogo de servicios con el modelo de UDDI (páginas blancas,
amarillas y verdes) y dos clientes en tecnologías distintas que descubren el servicio en tiempo de
ejecución.

La guía completa, con los conceptos de XML, XSD, SOAP y WSDL explicados desde cero, está en
[`docs/index.html`](docs/index.html).

## Componentes

| Carpeta | Contenido | Tecnología |
|---|---|---|
| `servicio-gestion/` | `ServicioGestionTecNM`: `AutenticarOperacion`, `RegistrarAlumnoYValidarXML`, `ProcesarCalculoReinscripcion`, `ConsultarHistorialAcademico` | Java 25, Metro (Jakarta XML Web Services) 4.0.5 |
| `servicio-catalogo/` | `ServicioCatalogoUDDI`: `ListarCategorias`, `BuscarPorCategoria`, `ObtenerDetalleServicio`, `ActualizarEndpoint` | Java 25, Metro 4.0.5 |
| `cliente-escolar-web/` | Cliente 1, Servicios Escolares: registro de alumnos, historial y catálogo | HTML y JavaScript, SOAP armado con `fetch` y `DOMParser` |
| `cliente-finanzas-py/` | Cliente 2, Finanzas: comprobantes de reinscripción | Python 3.14, zeep 4.3.3, Tkinter |
| `db/` | Scripts de creación y datos iniciales | PostgreSQL |
| `soapui/` | Proyecto de pruebas Request/Response | SoapUI 5.10.1 |
| `docs/` | Guía del proyecto | HTML |

Los tres módulos Java se construyen desde el `pom.xml` raíz y se despliegan como WAR en Tomcat 11.

## Requisitos

* JDK 25 y Maven 3.9 o posterior.
* Apache Tomcat 11 con el driver `postgresql-42.7.15.jar` en `$CATALINA_HOME/lib`.
* PostgreSQL (en este proyecto, un contenedor Docker llamado `postgres`).
* Python 3.14 para el cliente de Finanzas.
* SoapUI 5.10.1, opcional, para las pruebas.

## Instalación

### 1. Base de datos

```sh
docker exec -i postgres psql -U postgres -d postgres -v clave_app='LA_CLAVE' < db/01_base.sql
docker exec -i postgres psql -U tecnm_app -d tecnm < db/02_esquema.sql
docker exec -i postgres psql -U tecnm_app -d tecnm < db/03_datos.sql
```

`01_base.sql` crea el rol `tecnm_app` y la base `tecnm`. La contraseña se pasa como variable para que
no quede en el repositorio.

### 2. Tomcat

En `$CATALINA_HOME/conf/context.xml`, dentro de `<Context>`:

```xml
<Resource name="jdbc/tecnm" auth="Container" type="javax.sql.DataSource"
          driverClassName="org.postgresql.Driver"
          url="jdbc:postgresql://localhost:5432/tecnm"
          username="tecnm_app" password="LA_CLAVE"
          maxTotal="20" maxIdle="5" maxWaitMillis="10000"
          validationQuery="SELECT 1" testOnBorrow="true"/>
```

Opcional, en `$CATALINA_HOME/bin/setenv.sh`, para mensajes de validación en español y para que Metro
escriba cada sobre SOAP en `logs/catalina.out`:

```sh
CATALINA_OPTS="$CATALINA_OPTS -Duser.language=es -Duser.country=MX"
CATALINA_OPTS="$CATALINA_OPTS -Dcom.sun.xml.ws.transport.http.HttpAdapter.dump=true"
CATALINA_OPTS="$CATALINA_OPTS -Dcom.sun.xml.ws.transport.http.HttpAdapter.dumpTreshold=200000"
```

### 3. Compilar y desplegar

```sh
mvn package
cp servicio-gestion/target/servicio-gestion.war \
   servicio-catalogo/target/servicio-catalogo.war \
   cliente-escolar-web/target/cliente-escolar.war \
   $CATALINA_HOME/webapps/
$CATALINA_HOME/bin/startup.sh
```

`mvn package` también ejecuta las pruebas JUnit del servicio de gestión.

### 4. Cliente de Python

```sh
cd cliente-finanzas-py
python3.14 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/python app.py
```

## Direcciones

Con Tomcat en el puerto 8080:

| Recurso | URL |
|---|---|
| WSDL de gestión | `http://localhost:8080/servicio-gestion/ServicioGestionTecNM?wsdl` |
| WSDL del catálogo | `http://localhost:8080/servicio-catalogo/ServicioCatalogoUDDI?wsdl` |
| Cliente web | `http://localhost:8080/cliente-escolar/` |

Desde otro equipo se sustituye `localhost` por la IP del servidor.

## Descubrimiento dinámico

Los clientes no tienen escrita la URL del servicio de gestión. Su único dato fijo es la dirección del
catálogo:

* Cliente web: `cliente-escolar-web/src/main/webapp/config.json`, con una ruta relativa que el
  navegador completa con el host desde el que se abrió la página.
* Cliente Python: `cliente-finanzas-py/config.json`, o la variable de entorno `TECNM_CATALOGO_WSDL`,
  que tiene prioridad.

Al iniciar, cada cliente invoca `BuscarPorCategoria` ("Control Escolar" o "Finanzas"), toma la página
verde vigente y construye el proxy a partir de ese WSDL. Si el endpoint deja de responder, consulta de
nuevo el catálogo y reintenta una vez.

Las páginas verdes de los servicios del mismo Tomcat se guardan como ruta relativa. El catálogo las
completa con el host y el puerto de cada petición, así que un cambio de IP o de puerto no requiere
modificar la base de datos. `ActualizarEndpoint` registra una nueva ubicación (por ejemplo, una segunda
instancia de Tomcat) y la marca como la única vigente.

## Usuarios de prueba

| Usuario | Contraseña | Departamento |
|---|---|---|
| `escolares` | `Escolares2026` | Servicios Escolares |
| `finanzas` | `Finanzas2026` | Recursos Financieros |

`AutenticarOperacion` devuelve un token que viaja en el encabezado SOAP
`<Credenciales><TokenAcceso>` de las demás operaciones. Sin ese encabezado, o con un token inválido,
el servidor responde con un `soap:Fault`.

## Reglas de negocio

* Número de control: dos dígitos del año de ingreso, la clave del plantel `67` y cuatro dígitos
  (`22670101`). Lo valida `Alumno.xsd`.
* Reinscripción: cuota base de \$2,000 que incluye 7 materias, \$400 por materia extra, de 1 a 9
  materias. La beca (0 a 100 %) se aplica solo a la cuota base y los adeudos pendientes se suman al
  total. La fecha límite de pago es la de emisión más 10 días.
* Estatus: "No autorizado" si los datos son inválidos o hay un adeudo vencido; "En Proceso" si se
  solicita beca con promedio menor a 85 o sin promedio; "Autorizado" en los demás casos.

## Pruebas

* Unitarias: `mvn test` (calculadora de reinscripción y validación contra el XSD).
* SoapUI: abrir `soapui/TecNM-soapui-project.xml`. Todas las peticiones usan la propiedad de proyecto
  `servidor`, que se cambia en la pestaña Custom Properties del proyecto. En modo consola:

  ```sh
  testrunner.sh -r soapui/TecNM-soapui-project.xml
  ```
