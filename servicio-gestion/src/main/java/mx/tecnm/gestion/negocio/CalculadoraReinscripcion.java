package mx.tecnm.gestion.negocio;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import mx.tecnm.gestion.modelo.DesgloseCostos;
import mx.tecnm.gestion.modelo.EstatusAutorizacion;

/**
 * Reglas de reinscripción:
 * cuota base de $2,000 que incluye hasta 7 materias, $400 por cada materia adicional,
 * de 1 a 9 materias, beca de 0 a 100 % aplicada solo a la cuota base y adeudos sin pagar sumados al total.
 * Estatus, en orden de prioridad: No autorizado (datos inválidos o adeudos vencidos),
 * En Proceso (beca solicitada con promedio menor a 85 o sin promedio) y Autorizado.
 */
public final class CalculadoraReinscripcion {

    public static final BigDecimal CUOTA_BASE = new BigDecimal("2000.00");
    public static final BigDecimal COSTO_MATERIA_EXTRA = new BigDecimal("400.00");
    public static final int MATERIAS_INCLUIDAS = 7;
    public static final int MATERIAS_MINIMO = 1;
    public static final int MATERIAS_MAXIMO = 9;
    public static final BigDecimal PROMEDIO_MINIMO_BECA = new BigDecimal("85");
    public static final int DIAS_PARA_PAGAR = 10;

    public record Resultado(DesgloseCostos desglose, EstatusAutorizacion estatus, String motivo, LocalDate fechaLimitePago) {
    }

    private CalculadoraReinscripcion() {
    }

    public static Resultado calcular(int materias, double porcentajeBeca, BigDecimal promedio,
                                     List<Adeudo> adeudos, LocalDate hoy) {
        LocalDate fechaLimite = hoy.plusDays(DIAS_PARA_PAGAR);

        List<String> invalidos = new ArrayList<>();
        if (materias < MATERIAS_MINIMO || materias > MATERIAS_MAXIMO) {
            invalidos.add("materiasSeleccionadas debe estar entre " + MATERIAS_MINIMO + " y " + MATERIAS_MAXIMO
                    + " (se recibió " + materias + ")");
        }
        if (Double.isNaN(porcentajeBeca) || porcentajeBeca < 0 || porcentajeBeca > 100) {
            invalidos.add("porcentajeBeca debe estar entre 0 y 100 (se recibió " + porcentajeBeca + ")");
        }
        if (!invalidos.isEmpty()) {
            return new Resultado(desgloseEnCeros(), EstatusAutorizacion.NO_AUTORIZADO,
                    "Datos de entrada inválidos: " + String.join("; ", invalidos), fechaLimite);
        }

        int extra = Math.max(0, materias - MATERIAS_INCLUIDAS);
        BigDecimal costoExtra = COSTO_MATERIA_EXTRA.multiply(BigDecimal.valueOf(extra));
        BigDecimal descuento = CUOTA_BASE.multiply(BigDecimal.valueOf(porcentajeBeca))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal sumaAdeudos = adeudos.stream().map(Adeudo::monto)
                .reduce(BigDecimal.ZERO, BigDecimal::add).setScale(2, RoundingMode.HALF_UP);

        DesgloseCostos d = new DesgloseCostos();
        d.cuotaBase = CUOTA_BASE;
        d.materiasIncluidas = Math.min(materias, MATERIAS_INCLUIDAS);
        d.materiasExtra = extra;
        d.costoPorMateriaExtra = COSTO_MATERIA_EXTRA;
        d.costoMateriasExtra = costoExtra.setScale(2, RoundingMode.HALF_UP);
        d.descuentoBeca = descuento;
        d.adeudosPendientes = sumaAdeudos;
        d.total = CUOTA_BASE.add(costoExtra).subtract(descuento).add(sumaAdeudos).setScale(2, RoundingMode.HALF_UP);

        List<Adeudo> vencidos = adeudos.stream().filter(a -> a.vencido(hoy)).toList();
        if (!vencidos.isEmpty()) {
            String conceptos = String.join(", ", vencidos.stream()
                    .map(a -> a.concepto() + " (venció " + a.fechaVencimiento() + ")").toList());
            return new Resultado(d, EstatusAutorizacion.NO_AUTORIZADO, "Adeudos vencidos: " + conceptos, fechaLimite);
        }

        if (porcentajeBeca > 0 && (promedio == null || promedio.compareTo(PROMEDIO_MINIMO_BECA) < 0)) {
            String razon = promedio == null ? "el alumno no tiene promedio registrado"
                    : "el promedio " + promedio + " es menor a " + PROMEDIO_MINIMO_BECA;
            return new Resultado(d, EstatusAutorizacion.EN_PROCESO,
                    "Beca sujeta a revisión del comité: " + razon, fechaLimite);
        }

        return new Resultado(d, EstatusAutorizacion.AUTORIZADO, "Reinscripción autorizada", fechaLimite);
    }

    private static DesgloseCostos desgloseEnCeros() {
        BigDecimal cero = new BigDecimal("0.00");
        DesgloseCostos d = new DesgloseCostos();
        d.cuotaBase = cero;
        d.costoPorMateriaExtra = COSTO_MATERIA_EXTRA;
        d.costoMateriasExtra = cero;
        d.descuentoBeca = cero;
        d.adeudosPendientes = cero;
        d.total = cero;
        return d;
    }
}
