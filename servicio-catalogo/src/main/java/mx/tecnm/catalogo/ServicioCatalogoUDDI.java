package mx.tecnm.catalogo;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.SQLException;
import java.time.Duration;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.jws.WebMethod;
import jakarta.jws.WebParam;
import jakarta.jws.WebResult;
import jakarta.jws.WebService;
import jakarta.jws.soap.SOAPBinding;

import mx.tecnm.catalogo.modelo.ServicioRegistrado;

/**
 * Registro de servicios inspirado en UDDI. Los clientes solo conocen la URL de este catálogo;
 * la del servicio de negocio la obtienen de las páginas verdes en tiempo de ejecución.
 */
@WebService(serviceName = "ServicioCatalogoUDDI", portName = "ServicioCatalogoUDDIPort",
        name = "ServicioCatalogoUDDIPortType", targetNamespace = ServicioCatalogoUDDI.NS)
@SOAPBinding(style = SOAPBinding.Style.DOCUMENT, use = SOAPBinding.Use.LITERAL,
        parameterStyle = SOAPBinding.ParameterStyle.WRAPPED)
public class ServicioCatalogoUDDI {

    public static final String NS = "http://tecnm.mx/servicios/catalogo";

    private static final Logger LOG = Logger.getLogger(ServicioCatalogoUDDI.class.getName());
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private final RepositorioCatalogo repositorio = new RepositorioCatalogo();

    @WebMethod(operationName = "ListarCategorias")
    @WebResult(name = "categoria")
    public List<String> listarCategorias() throws ErrorCatalogo {
        try {
            return repositorio.categorias();
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    @WebMethod(operationName = "BuscarPorCategoria")
    @WebResult(name = "servicio")
    public List<ServicioRegistrado> buscarPorCategoria(@WebParam(name = "categoria") String categoria)
            throws ErrorCatalogo {
        if (categoria == null || categoria.isBlank()) {
            throw new ErrorCatalogo("CATEGORIA_VACIA", "Indique la categoría a buscar.");
        }
        try {
            return repositorio.buscarPorCategoria(categoria);
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    @WebMethod(operationName = "ObtenerDetalleServicio")
    @WebResult(name = "servicio")
    public ServicioRegistrado obtenerDetalleServicio(@WebParam(name = "nombreServicio") String nombreServicio)
            throws ErrorCatalogo {
        try {
            return repositorio.detalle(nombreServicio).orElseThrow(() -> noEncontrado(nombreServicio));
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    /**
     * Publica una nueva ubicación del servicio. Antes de aceptarla descarga el WSDL, para que el
     * catálogo nunca entregue a los clientes una dirección que no responde.
     */
    @WebMethod(operationName = "ActualizarEndpoint")
    @WebResult(name = "servicio")
    public ServicioRegistrado actualizarEndpoint(
            @WebParam(name = "nombreServicio") String nombreServicio,
            @WebParam(name = "urlWsdl") String urlWsdl,
            @WebParam(name = "version") String version) throws ErrorCatalogo {
        if (version == null || version.isBlank()) {
            throw new ErrorCatalogo("VERSION_VACIA", "Indique la versión del servicio.");
        }
        URI uri = validarUrl(urlWsdl);
        verificarWsdl(uri);
        try {
            return repositorio.actualizarEndpoint(nombreServicio, uri.toString(), version.trim())
                    .orElseThrow(() -> noEncontrado(nombreServicio));
        } catch (SQLException e) {
            throw errorInterno(e);
        }
    }

    private static URI validarUrl(String url) throws ErrorCatalogo {
        try {
            URI uri = new URI(url == null ? "" : url.trim());
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null) {
                throw new URISyntaxException(url, "se esperaba una URL http o https con host");
            }
            return uri;
        } catch (URISyntaxException e) {
            throw new ErrorCatalogo("URL_INVALIDA", "La URL del WSDL no es válida: " + e.getMessage());
        }
    }

    private static void verificarWsdl(URI uri) throws ErrorCatalogo {
        try {
            HttpResponse<String> r = HTTP.send(
                    HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(5)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200 || !r.body().contains("definitions")) {
                throw new ErrorCatalogo("WSDL_NO_DISPONIBLE",
                        "La URL respondió con HTTP " + r.statusCode() + " pero no devolvió un documento WSDL.");
            }
        } catch (IOException e) {
            throw new ErrorCatalogo("WSDL_NO_DISPONIBLE", "No se pudo descargar el WSDL de " + uri + ": " + e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ErrorCatalogo("WSDL_NO_DISPONIBLE", "Se interrumpió la verificación del WSDL.");
        }
    }

    private static ErrorCatalogo noEncontrado(String nombreServicio) {
        return new ErrorCatalogo("SERVICIO_NO_REGISTRADO",
                "No hay un servicio registrado con el nombre '" + nombreServicio + "'.");
    }

    private static ErrorCatalogo errorInterno(SQLException e) {
        LOG.log(Level.SEVERE, "Error de base de datos", e);
        return new ErrorCatalogo("ERROR_BASE_DATOS", "Error al acceder a la base de datos.");
    }
}
