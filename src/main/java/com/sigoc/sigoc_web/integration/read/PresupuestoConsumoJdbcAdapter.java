package com.sigoc.sigoc_web.integration.read;
import com.sigoc.sigoc_web.modules.abastecimiento.api.spi.ConsultaPresupuestoConsumo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
/** Lectura actual de InnoDB; las escrituras siguen en el propietario. Requiere la TX del comando. */
@Repository
public class PresupuestoConsumoJdbcAdapter implements ConsultaPresupuestoConsumo {
    private final JdbcTemplate jdbc;
    public PresupuestoConsumoJdbcAdapter(JdbcTemplate jdbc) {this.jdbc=jdbc;}
    public Presupuesto consultar(Integer partida, Integer material) {
        boolean lectura=org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly();
        String sqlPresupuesto=lectura?"SELECT cantidad_presupuestada FROM partida_material WHERE id_partida=? AND id_material=? AND activo=1"
                :"SELECT cantidad_presupuestada FROM partida_material WHERE id_partida=? AND id_material=? AND activo=1 FOR UPDATE";
        String sqlAvance=lectura?"SELECT porcentaje_avance FROM avance_partida WHERE id_partida=? AND activo=1 ORDER BY fecha_reporte DESC,id_avance DESC LIMIT 1"
                :"SELECT porcentaje_avance FROM avance_partida WHERE id_partida=? AND activo=1 ORDER BY fecha_reporte DESC,id_avance DESC LIMIT 1 FOR UPDATE";
        var cantidades=jdbc.query(sqlPresupuesto,
                (r,n)->r.getBigDecimal(1),partida,material);
        var avances=jdbc.query(sqlAvance,
                (r,n)->r.getBigDecimal(1),partida);
        return new Presupuesto(cantidades.isEmpty()?null:cantidades.getFirst(),avances.isEmpty()?BigDecimal.ZERO:avances.getFirst());
    }
}
