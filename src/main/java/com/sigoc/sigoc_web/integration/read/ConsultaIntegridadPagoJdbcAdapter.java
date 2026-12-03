package com.sigoc.sigoc_web.integration.read;
import com.sigoc.sigoc_web.modules.cobranza.api.spi.ConsultaIntegridadPagoPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
/** SQL de lectura permitido: pago e ingreso. Participa en la TX existente. */
@Repository
public class ConsultaIntegridadPagoJdbcAdapter implements ConsultaIntegridadPagoPort {
    private final JdbcTemplate jdbc;
    public ConsultaIntegridadPagoJdbcAdapter(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public Informe comprobar(Integer pago,Integer ingreso,Integer obra,BigDecimal monto,String captura){
        long pagos=captura==null?0:jdbc.queryForObject("SELECT COUNT(*) FROM pago WHERE id_captura_externa=?",Long.class,captura);
        long ingresos=pago==null?0:jdbc.queryForObject("SELECT COUNT(*) FROM ingreso WHERE id_pago=?",Long.class,pago);
        long enlaces=pago==null || ingreso==null?0:jdbc.queryForObject("""
                SELECT COUNT(*) FROM pago p JOIN ingreso i ON i.id_pago=p.id_pago
                 WHERE p.id_pago=? AND i.id_ingreso=? AND p.id_ingreso_generado=i.id_ingreso
                   AND p.id_obra=? AND i.id_obra=p.id_obra AND p.monto=? AND i.monto=p.monto
                   AND p.estado='APROBADO' AND p.activo=1 AND i.activo=1 AND p.id_captura_externa=?
                """,Long.class,pago,ingreso,obra,monto,captura);
        return new Informe(pagos,ingresos,enlaces==1);
    }
}
