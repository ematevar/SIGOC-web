package com.sigoc.sigoc_web.modules.abastecimiento.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.out.AutorizacionConsumoPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.sql.Statement;
@Repository
public class AutorizacionConsumoJdbcAdapter implements AutorizacionConsumoPort {
    private final JdbcTemplate jdbc;
    public AutorizacionConsumoJdbcAdapter(JdbcTemplate jdbc){this.jdbc=jdbc;}
    public BigDecimal limite(Integer partida,Integer material,LocalDate hoy){
        String sql=org.springframework.transaction.support.TransactionSynchronizationManager.isCurrentTransactionReadOnly()
                ?"SELECT limite_total FROM autorizacion_consumo WHERE id_partida=? AND id_material=? AND valido_hasta>=?"
                :"SELECT limite_total FROM autorizacion_consumo WHERE id_partida=? AND id_material=? AND valido_hasta>=? FOR UPDATE";
        var valores=jdbc.query(sql,
                (r,n)->r.getBigDecimal(1),partida,material,hoy);
        return valores.stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
    }
    public long autorizar(Integer partida,Integer material,BigDecimal limite,LocalDate vence,String motivo,Integer usuario){
        var key=new GeneratedKeyHolder();
        jdbc.update(c->{var p=c.prepareStatement("INSERT INTO autorizacion_consumo(id_partida,id_material,limite_total,valido_hasta,motivo,id_usuario,creada) VALUES(?,?,?,?,?,?,CURRENT_TIMESTAMP)",Statement.RETURN_GENERATED_KEYS);
            p.setInt(1,partida);p.setInt(2,material);p.setBigDecimal(3,limite);p.setObject(4,vence);p.setString(5,motivo);p.setInt(6,usuario);return p;},key);
        return java.util.Objects.requireNonNull(key.getKey()).longValue();
    }
}
