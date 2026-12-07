package com.sigoc.sigoc_web.modules.obras.domain.ports.in;

import com.sigoc.sigoc_web.shared.kernel.OperacionSoloLectura;

import com.sigoc.sigoc_web.modules.obras.domain.models.Partida;
import com.sigoc.sigoc_web.modules.obras.domain.models.PartidaMaterial;
import com.sigoc.sigoc_web.domain.models.UsuarioSesion;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * CU-04: Gestión de partidas presupuestales y materiales asignados por partida.
 */
public interface GestionarPartidaUseCase {
    @OperacionSoloLectura
    List<Partida> listar(UsuarioSesion actor, Integer idObra);

    Partida guardar(UsuarioSesion actor, Integer idPartida, Integer idObra,
                    String nombre, String unidadMedida,
                    BigDecimal metradoPlanificado, BigDecimal pesoPresupuestal);

    void eliminar(UsuarioSesion actor, Integer idPartida);

    Partida programar(UsuarioSesion actor, Integer idPartida, Integer idObra, LocalDate inicio, LocalDate fin);
    Partida programar(UsuarioSesion actor, Integer idPartida, Integer idObra, LocalDate inicio, LocalDate fin, Boolean critica);

    @OperacionSoloLectura
    List<PartidaMaterial> listarMateriales(UsuarioSesion actor, Integer idPartida);

    PartidaMaterial asignarMaterial(UsuarioSesion actor, Integer idPartida,
                                    Integer idMaterial, BigDecimal cantidadPresupuestada);

    void eliminarMaterial(UsuarioSesion actor, Integer idPartidaMaterial);
}
