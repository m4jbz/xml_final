package mx.tecnm.gestion.negocio;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Adeudo sin pagar del alumno. */
public record Adeudo(String concepto, BigDecimal monto, LocalDate fechaVencimiento) {

    public boolean vencido(LocalDate hoy) {
        return fechaVencimiento.isBefore(hoy);
    }
}
