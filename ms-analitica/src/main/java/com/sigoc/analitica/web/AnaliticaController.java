package com.sigoc.analitica.web;

import com.sigoc.analitica.modelos.BosqueAislamiento;
import com.sigoc.analitica.modelos.RegresionLineal;
import com.sigoc.analitica.modelos.RiesgoAtraso;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

/** Contrato v1. Solo recibe identificadores opacos y números; no guarda ni registra nada. */
@RestController
@RequestMapping("/api/v1")
public class AnaliticaController {

    private static final int MAXIMO = 5000;
    private static final int MINIMO_ANOMALIAS = 8;

    private final RiesgoAtraso riesgo;

    public AnaliticaController(RiesgoAtraso riesgo) {
        this.riesgo = riesgo;
    }

    public record Obra(String id, double tiempo, double brecha, double asistencia, double lluvia) {
    }

    public record PedidoRiesgo(List<Obra> muestras) {
    }

    public record Probabilidad(String id, double probabilidad) {
    }

    public record RespuestaRiesgo(List<Probabilidad> resultados) {
    }

    public record Muestra(String id, double[] valores) {
        public Muestra { valores = valores == null ? null : valores.clone(); }
        @Override public double[] valores() { return valores == null ? null : valores.clone(); }
        @Override public boolean equals(Object objeto) {
            return objeto instanceof Muestra otro && java.util.Objects.equals(id, otro.id) && java.util.Arrays.equals(valores, otro.valores);
        }
        @Override public int hashCode() { return java.util.Objects.hash(id, java.util.Arrays.hashCode(valores)); }
        @Override public String toString() { return "Muestra[" + "id=" + id + ", " + "valores=" + java.util.Arrays.toString(valores) + "]"; }
    }

    public record PedidoAnomalias(List<Muestra> muestras) {
    }

    public record Anomalia(String id, double puntaje, boolean atipico, int variable) {
    }

    public record RespuestaAnomalias(boolean suficiente, List<Anomalia> resultados) {
    }

    public record PedidoTendencias(int horizonte, List<Muestra> series) {
    }

    public record Pronostico(String id, double pendiente, double[] pronostico) {
        public Pronostico { pronostico = pronostico == null ? null : pronostico.clone(); }
        @Override public double[] pronostico() { return pronostico == null ? null : pronostico.clone(); }
        @Override public boolean equals(Object objeto) {
            return objeto instanceof Pronostico otro && java.util.Objects.equals(id, otro.id) && Double.compare(pendiente, otro.pendiente) == 0 && java.util.Arrays.equals(pronostico, otro.pronostico);
        }
        @Override public int hashCode() { return java.util.Objects.hash(id, pendiente, java.util.Arrays.hashCode(pronostico)); }
        @Override public String toString() { return "Pronostico[" + "id=" + id + ", " + "pendiente=" + pendiente + ", " + "pronostico=" + java.util.Arrays.toString(pronostico) + "]"; }
    }

    public record RespuestaTendencias(List<Pronostico> resultados) {
    }

    @PostMapping("/riesgo-atraso")
    public RespuestaRiesgo riesgo(@RequestBody PedidoRiesgo pedido) {
        exigir(pedido.muestras() != null && pedido.muestras().size() <= MAXIMO);
        return new RespuestaRiesgo(pedido.muestras().stream().map(o -> {
            exigir(o != null && o.id() != null && finitos(o.tiempo(), o.brecha(), o.asistencia(), o.lluvia()));
            return new Probabilidad(o.id(), riesgo.probabilidad(o.tiempo(), o.brecha(), o.asistencia(), o.lluvia()));
        }).toList());
    }

    @PostMapping("/anomalias")
    public RespuestaAnomalias anomalias(@RequestBody PedidoAnomalias pedido) {
        List<Muestra> muestras = pedido.muestras();
        validar(muestras, 8);
        if (muestras.size() < MINIMO_ANOMALIAS) {
            return new RespuestaAnomalias(false, List.of());
        }
        int dimensiones = muestras.getFirst().valores().length;
        exigir(muestras.stream().allMatch(m -> m.valores().length == dimensiones));
        var evaluadas = BosqueAislamiento.evaluar(
                muestras.stream().map(Muestra::valores).toArray(double[][]::new), 42);
        List<Anomalia> resultados = new ArrayList<>(muestras.size());
        for (int i = 0; i < muestras.size(); i++) {
            var r = evaluadas.get(i);
            resultados.add(new Anomalia(muestras.get(i).id(), r.puntaje(), r.atipico(), r.variable()));
        }
        return new RespuestaAnomalias(true, resultados);
    }

    @PostMapping("/tendencias")
    public RespuestaTendencias tendencias(@RequestBody PedidoTendencias pedido) {
        exigir(pedido.horizonte() >= 1 && pedido.horizonte() <= 12);
        validar(pedido.series(), 120);
        return new RespuestaTendencias(pedido.series().stream().map(s -> {
            var t = RegresionLineal.ajustar(s.valores(), pedido.horizonte());
            return new Pronostico(s.id(), t.pendiente(), t.pronostico());
        }).toList());
    }

    private static void validar(List<Muestra> muestras, int largoMaximo) {
        exigir(muestras != null && muestras.size() <= MAXIMO);
        for (Muestra m : muestras) {
            exigir(m != null && m.id() != null && m.valores() != null && m.valores().length >= 1
                    && m.valores().length <= largoMaximo && finitos(m.valores()));
        }
    }

    private static boolean finitos(double... valores) {
        for (double v : valores) {
            if (!Double.isFinite(v)) return false;
        }
        return true;
    }

    private static void exigir(boolean condicion) {
        if (!condicion) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST);
        }
    }
}
