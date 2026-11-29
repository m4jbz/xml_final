package mx.tecnm.gestion.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ValidadorAlumnoXmlTest {

    private final ValidadorAlumnoXml validador = new ValidadorAlumnoXml();

    private static String alumno(String cuerpo) {
        return "<Alumno xmlns=\"http://tecnm.mx/esquemas/alumno\">" + cuerpo + "</Alumno>";
    }

    private static final String VALIDO = alumno("""
            <NumeroControl>25670450</NumeroControl>
            <ApellidoPaterno>Núñez</ApellidoPaterno>
            <ApellidoMaterno>O'Farrill</ApellidoMaterno>
            <Nombre>María José</Nombre>
            <Domicilio>Calle Juárez 10, Col. Centro, Iguala, Gro.</Domicilio>
            <Telefono>7331112233</Telefono>
            <Carrera>ISC</Carrera>
            <Semestre>1</Semestre>
            """);

    @Test
    void expedienteValidoSeExtrae() {
        var r = validador.validar(VALIDO);
        assertTrue(r.valido(), () -> String.join("\n", r.errores()));
        assertEquals("25670450", r.alumno().numeroControl());
        assertEquals("María José", r.alumno().nombre());
        assertEquals("O'Farrill", r.alumno().apellidoMaterno());
        assertEquals(1, r.alumno().semestre());
    }

    @Test
    void apellidoMaternoEsOpcional() {
        var r = validador.validar(VALIDO.replace("<ApellidoMaterno>O'Farrill</ApellidoMaterno>", ""));
        assertTrue(r.valido(), () -> String.join("\n", r.errores()));
        assertNull(r.alumno().apellidoMaterno());
    }

    @Test
    void semestreFueraDeRango() {
        var r = validador.validar(VALIDO.replace("<Semestre>1</Semestre>", "<Semestre>15</Semestre>"));
        assertFalse(r.valido());
        assertTrue(r.errores().stream().anyMatch(e -> e.contains("15")));
    }

    @Test
    void carreraNoPermitida() {
        assertFalse(validador.validar(VALIDO.replace("<Carrera>ISC</Carrera>", "<Carrera>MED</Carrera>")).valido());
    }

    @Test
    void numeroControlConFormatoIncorrecto() {
        // Corto, largo, con letra, de otro plantel y con el 67 fuera de lugar.
        for (String nc : new String[] {"2567", "256704501", "C25670450", "25680450", "67250450"}) {
            assertFalse(validador.validar(VALIDO.replace("25670450", nc)).valido(), nc);
        }
    }

    @Test
    void elementoObligatorioFaltante() {
        var r = validador.validar(VALIDO.replace("<Telefono>7331112233</Telefono>", ""));
        assertFalse(r.valido());
        assertTrue(r.errores().getFirst().startsWith("Línea "));
    }

    @Test
    void ordenIncorrecto() {
        String desordenado = VALIDO.replace("<Nombre>María José</Nombre>", "")
                .replace("<NumeroControl>", "<Nombre>María José</Nombre><NumeroControl>");
        assertFalse(validador.validar(desordenado).valido());
    }

    @Test
    void sinEspacioDeNombres() {
        assertFalse(validador.validar(VALIDO.replace(" xmlns=\"http://tecnm.mx/esquemas/alumno\"", "")).valido());
    }

    @Test
    void xmlMalFormado() {
        var r = validador.validar(VALIDO.replace("</Semestre>", "</Semestr>"));
        assertFalse(r.valido());
        assertEquals(1, r.errores().size());
    }

    @Test
    void doctypeRechazado() {
        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/passwd\">]>" + VALIDO;
        assertFalse(validador.validar(xxe).valido());
    }

    @Test
    void cadenaVacia() {
        assertFalse(validador.validar("  ").valido());
    }
}
