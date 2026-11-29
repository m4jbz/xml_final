package mx.tecnm.gestion.negocio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import mx.tecnm.gestion.modelo.EstatusAutorizacion;

class CalculadoraReinscripcionTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);
    private static final BigDecimal PROMEDIO_ALTO = new BigDecimal("92.00");

    private static BigDecimal d(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void cargaNormalSinBecaSinAdeudos() {
        var r = CalculadoraReinscripcion.calcular(6, 0, PROMEDIO_ALTO, List.of(), HOY);
        assertEquals(EstatusAutorizacion.AUTORIZADO, r.estatus());
        assertEquals(d("2000.00"), r.desglose().total);
        assertEquals(0, r.desglose().materiasExtra);
        assertEquals(LocalDate.of(2026, 12, 7), r.fechaLimitePago());
    }

    @Test
    void materiasExtraSeCobranA400() {
        var r = CalculadoraReinscripcion.calcular(9, 0, PROMEDIO_ALTO, List.of(), HOY);
        assertEquals(2, r.desglose().materiasExtra);
        assertEquals(d("800.00"), r.desglose().costoMateriasExtra);
        assertEquals(d("2800.00"), r.desglose().total);
    }

    @Test
    void becaSoloSobreCuotaBase() {
        var r = CalculadoraReinscripcion.calcular(8, 50, PROMEDIO_ALTO, List.of(), HOY);
        assertEquals(EstatusAutorizacion.AUTORIZADO, r.estatus());
        assertEquals(d("1000.00"), r.desglose().descuentoBeca);
        assertEquals(d("1400.00"), r.desglose().total);
    }

    @Test
    void becaConPromedioMenorA85QuedaEnProceso() {
        var r = CalculadoraReinscripcion.calcular(6, 30, d("78.00"), List.of(), HOY);
        assertEquals(EstatusAutorizacion.EN_PROCESO, r.estatus());
        assertEquals(d("1400.00"), r.desglose().total);
    }

    @Test
    void becaSinPromedioQuedaEnProceso() {
        var r = CalculadoraReinscripcion.calcular(6, 20, null, List.of(), HOY);
        assertEquals(EstatusAutorizacion.EN_PROCESO, r.estatus());
    }

    @Test
    void sinBecaElPromedioBajoNoImporta() {
        var r = CalculadoraReinscripcion.calcular(6, 0, d("67.00"), List.of(), HOY);
        assertEquals(EstatusAutorizacion.AUTORIZADO, r.estatus());
    }

    @Test
    void adeudoNoVencidoSeSumaAlTotal() {
        var adeudo = new Adeudo("Credencial", d("150.00"), LocalDate.of(2027, 1, 15));
        var r = CalculadoraReinscripcion.calcular(6, 0, PROMEDIO_ALTO, List.of(adeudo), HOY);
        assertEquals(EstatusAutorizacion.AUTORIZADO, r.estatus());
        assertEquals(d("150.00"), r.desglose().adeudosPendientes);
        assertEquals(d("2150.00"), r.desglose().total);
    }

    @Test
    void adeudoVencidoImpideAutorizar() {
        var adeudo = new Adeudo("Multa de biblioteca", d("120.00"), LocalDate.of(2026, 10, 31));
        var r = CalculadoraReinscripcion.calcular(6, 50, PROMEDIO_ALTO, List.of(adeudo), HOY);
        assertEquals(EstatusAutorizacion.NO_AUTORIZADO, r.estatus());
        assertTrue(r.motivo().contains("Multa de biblioteca"));
    }

    @Test
    void adeudoQueVenceHoyNoEstaVencido() {
        var adeudo = new Adeudo("Credencial", d("150.00"), HOY);
        var r = CalculadoraReinscripcion.calcular(6, 0, PROMEDIO_ALTO, List.of(adeudo), HOY);
        assertEquals(EstatusAutorizacion.AUTORIZADO, r.estatus());
    }

    @Test
    void materiasFueraDeRangoNoSeAutorizan() {
        assertEquals(EstatusAutorizacion.NO_AUTORIZADO,
                CalculadoraReinscripcion.calcular(0, 0, PROMEDIO_ALTO, List.of(), HOY).estatus());
        var r = CalculadoraReinscripcion.calcular(10, 0, PROMEDIO_ALTO, List.of(), HOY);
        assertEquals(EstatusAutorizacion.NO_AUTORIZADO, r.estatus());
        assertEquals(d("0.00"), r.desglose().total);
    }

    @Test
    void becaFueraDeRangoNoSeAutoriza() {
        assertEquals(EstatusAutorizacion.NO_AUTORIZADO,
                CalculadoraReinscripcion.calcular(6, 120, PROMEDIO_ALTO, List.of(), HOY).estatus());
        assertEquals(EstatusAutorizacion.NO_AUTORIZADO,
                CalculadoraReinscripcion.calcular(6, -5, PROMEDIO_ALTO, List.of(), HOY).estatus());
    }
}
