// Sin esto JAXB colocaría los tipos complejos en un espacio de nombres derivado del paquete
// (http://modelo.gestion.tecnm.mx/) y el WSDL importaría un segundo esquema.
@XmlSchema(namespace = Ns.GESTION)
package mx.tecnm.gestion.modelo;

import jakarta.xml.bind.annotation.XmlSchema;
