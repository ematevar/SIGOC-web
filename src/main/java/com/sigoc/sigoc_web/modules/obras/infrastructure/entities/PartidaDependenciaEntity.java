package com.sigoc.sigoc_web.modules.obras.infrastructure.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "partida_dependencia")
public class PartidaDependenciaEntity extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_dependencia")
    @lombok.Getter @lombok.Setter
    private Integer idDependencia;

    @Column(name = "id_obra", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idObra;

    @Column(name = "id_partida_origen", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idPartidaOrigen;

    @Column(name = "id_partida_destino", nullable = false)
    @lombok.Getter @lombok.Setter
    private Integer idPartidaDestino;

    @Column(name = "tipo", nullable = false, length = 2)
    @lombok.Getter @lombok.Setter
    private String tipo;

    @Column(name = "desfase_dias", nullable = false)
    @lombok.Getter @lombok.Setter
    private int desfaseDias;

    @Column(name = "activo", nullable = false)
    private boolean activo = true;

    @Column(name = "fecha_borrado")
    @lombok.Getter @lombok.Setter
    private LocalDateTime fechaBorrado;

    public PartidaDependenciaEntity() {
    }

    public boolean isActivo() {
        return activo;
    }

    public void setActivo(boolean activo) {
        this.activo = activo;
    }
}
