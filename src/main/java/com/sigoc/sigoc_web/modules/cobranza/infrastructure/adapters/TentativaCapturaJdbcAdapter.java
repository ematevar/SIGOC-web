package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.TentativaCapturaPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.util.*;
/** Persistencia JDBC aditiva; no usa ddl-auto ni crea su propia TX. */
@Repository
public class TentativaCapturaJdbcAdapter implements TentativaCapturaPort {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;
    private static final String COLUMNAS="id_tentativa,id_comprobante,id_valorizacion,id_obra,serie_numero,proveedor,id_orden_externa,total_pen,monto_usd,tipo_cambio,estado,version,id_captura_externa,monto_capturado,moneda,motivo,id_pago,evidencia,huella_sha256,id_operador,creada,actualizada";
    public TentativaCapturaJdbcAdapter(JdbcTemplate jdbc){this.jdbc=jdbc;this.named=new NamedParameterJdbcTemplate(jdbc);}
    private boolean existeTabla(){
        return Boolean.TRUE.equals(jdbc.execute((ConnectionCallback<Boolean>) c->{
            try(var tablas=c.getMetaData().getTables(c.getCatalog(),null,"%",new String[]{"TABLE"})){
                while(tablas.next()) if("tentativa_captura".equalsIgnoreCase(tablas.getString("TABLE_NAME"))) return true;
                return false;
            }
        }));
    }
    public void verificarEsquema(){
        if(!existeTabla())throw new IllegalStateException("Falta el esquema de tentativas; ejecutar Flyway antes del arranque.");
        jdbc.queryForList("SELECT "+COLUMNAS+" FROM tentativa_captura WHERE 1=0");
        var indices=jdbc.execute((ConnectionCallback<Map<String,SortedMap<Integer,String>>>) c->{
            Map<String,SortedMap<Integer,String>> encontrados=new HashMap<>();
            try(var filas=c.getMetaData().getIndexInfo(c.getCatalog(),null,"tentativa_captura",true,false)){
                while(filas.next()){
                    String indice=filas.getString("INDEX_NAME"),columna=filas.getString("COLUMN_NAME");
                    if(indice!=null && columna!=null)encontrados.computeIfAbsent(indice.toLowerCase(java.util.Locale.ROOT),k->new TreeMap<>())
                            .put(filas.getInt("ORDINAL_POSITION"),columna.toLowerCase(java.util.Locale.ROOT));
                }
            }
            return encontrados;
        });
        Map<String,List<String>> exigidos=Map.of("primary",List.of("id_tentativa"),
                "uq_tentativa_orden",List.of("proveedor","id_orden_externa"),
                "uq_tentativa_captura",List.of("proveedor","id_captura_externa"),
                "uq_tentativa_abierta",List.of("comprobante_abierto"));
        for(var entrada:exigidos.entrySet())if(indices==null || !new ArrayList<>(indices.getOrDefault(entrada.getKey(),new TreeMap<>()).values()).equals(entrada.getValue()))
            throw new IllegalStateException("Indice de identidad incompatible: "+entrada.getKey()+".");

    }
    private void exigirTx(){
        if(!TransactionSynchronizationManager.isActualTransactionActive() || TransactionSynchronizationManager.isCurrentTransactionReadOnly())
            throw new IllegalStateException("La tentativa requiere la TX de escritura del llamador.");
    }
    private static final String SELECT_BASE="SELECT "+COLUMNAS+" FROM tentativa_captura WHERE ";
    private static final String SQL_POR_ID=SELECT_BASE+"id_tentativa=?";
    private static final String SQL_POR_ID_PARA_ACTUALIZAR=SELECT_BASE+"id_tentativa=? FOR UPDATE";
    private static final String SQL_POR_ORDEN=SELECT_BASE+"proveedor=? AND id_orden_externa=?";
    private static final String SQL_ABIERTA_POR_COMPROBANTE=SELECT_BASE+"comprobante_abierto=?";
    private static final String SQL_PENDIENTES=SELECT_BASE+"comprobante_abierto IS NOT NULL ORDER BY creada,id_tentativa";
    public Optional<TentativaCaptura> findById(String id){return buscar(SQL_POR_ID,id);}
    public Optional<TentativaCaptura> findByIdParaActualizar(String id){exigirTx();return buscar(SQL_POR_ID_PARA_ACTUALIZAR,id);}
    public Optional<TentativaCaptura> findByOrden(String proveedor,String orden){return buscar(SQL_POR_ORDEN,proveedor,orden);}
    public Optional<TentativaCaptura> findAbiertaByComprobante(Integer id){return buscar(SQL_ABIERTA_POR_COMPROBANTE,id);}
    public List<TentativaCaptura> pendientes(){return jdbc.query(SQL_PENDIENTES,this::leer);}
    /** Solo recibe sentencias constantes; los valores siempre viajan como parametros enlazados. */
    private Optional<TentativaCaptura> buscar(String sql,Object... valores){
        return jdbc.query(sql,this::leer,valores).stream().findFirst();
    }
    public void insertar(TentativaCaptura t){
        exigirTx();
        if(t.version()!=0 || t.estado()!=TentativaCaptura.Estado.RESERVADA)throw new ReglaNegocioException("La tentativa nueva debe estar reservada en version cero.");
        named.update("INSERT INTO tentativa_captura ("+COLUMNAS+") VALUES (:id_tentativa,:id_comprobante,:id_valorizacion,:id_obra,:serie_numero,:proveedor,:id_orden_externa,:total_pen,:monto_usd,:tipo_cambio,:estado,:version,:id_captura_externa,:monto_capturado,:moneda,:motivo,:id_pago,:evidencia,:huella_sha256,:id_operador,:creada,:actualizada)",parametros(t));
    }
    public void actualizar(TentativaCaptura t,long anterior){
        exigirTx();
        if(t.version()!=anterior+1)throw new ReglaNegocioException("Version de tentativa invalida.");
        int n=named.update("UPDATE tentativa_captura SET estado=:estado,version=:version,id_captura_externa=:id_captura_externa,monto_capturado=:monto_capturado,moneda=:moneda,motivo=:motivo,id_pago=:id_pago,evidencia=:evidencia,huella_sha256=:huella_sha256,id_operador=:id_operador,actualizada=:actualizada WHERE id_tentativa=:id_tentativa AND version=:anterior",parametros(t).addValue("anterior",anterior));
        if(n!=1)throw new ReglaNegocioException("La tentativa cambio; vuelve a comprobar estado e idempotencia antes de resolver.");
    }
    private MapSqlParameterSource parametros(TentativaCaptura t){
        var p=new MapSqlParameterSource();
        p.addValue("id_tentativa",t.id());
        p.addValue("id_comprobante",t.idComprobante());
        p.addValue("id_valorizacion",t.idValorizacion());
        p.addValue("id_obra",t.idObra());
        p.addValue("serie_numero",t.serieNumero());
        p.addValue("proveedor",t.proveedor());
        p.addValue("id_orden_externa",t.idOrdenExterna());
        p.addValue("total_pen",t.totalPen());
        p.addValue("monto_usd",t.montoUsd());
        p.addValue("tipo_cambio",t.tipoCambio());
        p.addValue("estado",t.estado().name());
        p.addValue("version",t.version());
        p.addValue("id_captura_externa",t.idCapturaExterna());
        p.addValue("monto_capturado",t.montoCapturado());
        p.addValue("moneda",t.moneda());
        p.addValue("motivo",t.motivo());
        p.addValue("id_pago",t.idPago());
        p.addValue("evidencia",t.evidencia());
        p.addValue("huella_sha256",t.huellaSha256());
        p.addValue("id_operador",t.idOperador());
        p.addValue("creada",t.creada());
        p.addValue("actualizada",t.actualizada());
        return p;
    }
    private TentativaCaptura leer(java.sql.ResultSet r,int fila) throws java.sql.SQLException {
        return new TentativaCaptura(r.getString("id_tentativa"),
                r.getObject("id_comprobante",Integer.class),
                r.getObject("id_valorizacion",Integer.class),
                r.getObject("id_obra",Integer.class),
                r.getString("serie_numero"),
                r.getString("proveedor"),
                r.getString("id_orden_externa"),
                r.getBigDecimal("total_pen"),
                r.getBigDecimal("monto_usd"),
                r.getBigDecimal("tipo_cambio"),
                TentativaCaptura.Estado.valueOf(r.getString("estado")),
                r.getLong("version"),
                r.getString("id_captura_externa"),
                r.getBigDecimal("monto_capturado"),
                r.getString("moneda"),
                r.getString("motivo"),
                r.getObject("id_pago",Integer.class),
                r.getString("evidencia"),
                r.getString("huella_sha256"),
                r.getObject("id_operador",Integer.class),
                r.getTimestamp("creada").toLocalDateTime(),
                r.getTimestamp("actualizada").toLocalDateTime());
    }
}
