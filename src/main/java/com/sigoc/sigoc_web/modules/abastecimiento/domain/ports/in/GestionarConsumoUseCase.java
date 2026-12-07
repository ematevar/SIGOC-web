package com.sigoc.sigoc_web.modules.abastecimiento.domain.ports.in;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import com.sigoc.sigoc_web.modules.abastecimiento.domain.models.ConsumoMaterial;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * CU-08: Registro de consumos de materiales por partida y control de stock mínimo.
 */
public interface GestionarConsumoUseCase {

    record ResultadoConsumo(ConsumoMaterial consumo, BigDecimal stockResultante, boolean alertaStockMinimo,
                            BigDecimal desvioPorcentual, boolean alertaSobreconsumo) {
    }

    @OperacionSoloLectura
    List<ConsumoMaterial> listar(UsuarioSesion actor, Integer idPartida);

    ResultadoConsumo registrar(UsuarioSesion actor, Integer idMaterial, Integer idPartida,
                               LocalDate fechaConsumo, BigDecimal cantidad);

    @OperacionSoloLectura
    BigDecimal obtenerAcumulado(UsuarioSesion actor, Integer idPartida, Integer idMaterial);

    long autorizar(UsuarioSesion actor,Integer idPartida,Integer idMaterial,BigDecimal limite,
                   LocalDate validoHasta,String motivo);

    record EvaluacionConsumo(BigDecimal presupuesto,BigDecimal acumulado,BigDecimal porcentajeConsumido,
                             BigDecimal avanceFisico,BigDecimal desvio,BigDecimal limite,boolean excede) {}
    @OperacionSoloLectura
    EvaluacionConsumo evaluar(UsuarioSesion actor,Integer idPartida,Integer idMaterial,BigDecimal cantidad);
}
