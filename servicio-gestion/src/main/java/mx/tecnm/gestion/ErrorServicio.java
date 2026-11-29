package mx.tecnm.gestion;

import jakarta.xml.ws.WebFault;

import mx.tecnm.gestion.modelo.InfoError;
import mx.tecnm.gestion.modelo.Ns;

/** Se declara en el portType como {@code <wsdl:fault>} y viaja como soap:Fault con InfoError en el detalle. */
@WebFault(name = "ErrorServicio", targetNamespace = Ns.GESTION)
public class ErrorServicio extends Exception {

    private final InfoError faultInfo;

    public ErrorServicio(String codigo, String mensaje) {
        super(mensaje);
        this.faultInfo = new InfoError(codigo, mensaje);
    }

    public ErrorServicio(String mensaje, InfoError faultInfo) {
        super(mensaje);
        this.faultInfo = faultInfo;
    }

    public InfoError getFaultInfo() {
        return faultInfo;
    }
}
