package mx.tecnm.gestion.datos;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

import mx.tecnm.gestion.modelo.DesgloseCostos;
import mx.tecnm.gestion.modelo.EstatusAutorizacion;
import mx.tecnm.gestion.negocio.Adeudo;

public final class RepositorioFinanzas {

    public record ComprobanteGuardado(String folio, OffsetDateTime fechaEmision) {
    }

    public List<Adeudo> adeudosSinPagar(String numeroControl) throws SQLException {
        String sql = """
                SELECT concepto, monto, fecha_vencimiento FROM finanzas.adeudo
                WHERE numero_control = ? AND NOT pagado
                ORDER BY fecha_vencimiento
                """;
        List<Adeudo> lista = new ArrayList<>();
        try (Connection c = BaseDatos.conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, numeroControl);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    lista.add(new Adeudo(rs.getString("concepto"), rs.getBigDecimal("monto"),
                            rs.getObject("fecha_vencimiento", LocalDate.class)));
                }
            }
        }
        return lista;
    }

    /** Asigna el folio con la secuencia y guarda el comprobante en una sola sentencia. */
    public ComprobanteGuardado guardar(String numeroControl, int materias, double beca, BigDecimal promedio,
                                       DesgloseCostos d, EstatusAutorizacion estatus, String motivo,
                                       LocalDate fechaLimite) throws SQLException {
        String sql = """
                INSERT INTO finanzas.comprobante
                    (folio, numero_control, fecha_limite_pago, materias_seleccionadas, porcentaje_beca, promedio,
                     cuota_base, materias_extra, costo_materias_extra, descuento_beca, adeudos_pendientes,
                     total, estatus, motivo)
                VALUES ('REI-' || to_char(now(), 'YYYY') || '-' || lpad(nextval('finanzas.folio_seq')::text, 6, '0'),
                        ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING folio, fecha_emision
                """;
        try (Connection c = BaseDatos.conexion(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, numeroControl);
            ps.setObject(2, fechaLimite);
            ps.setInt(3, materias);
            ps.setBigDecimal(4, BigDecimal.valueOf(beca));
            ps.setBigDecimal(5, promedio);
            ps.setBigDecimal(6, d.cuotaBase);
            ps.setInt(7, d.materiasExtra);
            ps.setBigDecimal(8, d.costoMateriasExtra);
            ps.setBigDecimal(9, d.descuentoBeca);
            ps.setBigDecimal(10, d.adeudosPendientes);
            ps.setBigDecimal(11, d.total);
            ps.setString(12, estatus.texto());
            ps.setString(13, motivo);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new ComprobanteGuardado(rs.getString("folio"), rs.getObject("fecha_emision", OffsetDateTime.class));
            }
        }
    }
}
