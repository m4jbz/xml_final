package mx.tecnm.catalogo;

import jakarta.xml.ws.WebFault;

import mx.tecnm.catalogo.modelo.InfoError;

@WebFault(name = "ErrorCatalogo", targetNamespace = ServicioCatalogoUDDI.NS)
public class ErrorCatalogo extends Exception {

    private final InfoError faultInfo;

    public ErrorCatalogo(String codigo, String mensaje) {
        super(mensaje);
        this.faultInfo = new InfoError(codigo, mensaje);
    }

    public ErrorCatalogo(String mensaje, InfoError faultInfo) {
        super(mensaje);
        this.faultInfo = faultInfo;
    }

    public InfoError getFaultInfo() {
        return faultInfo;
    }
}
