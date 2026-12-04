package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.personal.domain.models.RetoVida;
import com.sigoc.sigoc_web.modules.personal.domain.ports.out.RetoVidaPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Retos en memoria, de un solo uso; la vigencia (45 s) viene en {@link RetoVida#expiraEn()}.
 * Válido para una única instancia del servidor.
 */
@Component
public class RetoVidaMemoriaAdapter implements RetoVidaPort {

    static final int CAPACIDAD = 1000;

    private final Map<String, RetoVida> retos = new ConcurrentHashMap<>();
    private final Clock clock;

    public RetoVidaMemoriaAdapter(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void guardar(RetoVida reto) {
        Instant ahora = clock.instant();
        retos.values().removeIf(r -> !r.vigente(ahora));
        if (retos.size() >= CAPACIDAD) {
            throw new ReglaNegocioException("Hay demasiadas marcaciones en curso. Intenta en unos segundos.");
        }
        retos.put(reto.idReto(), reto);
    }

    @Override
    public Optional<RetoVida> consumir(String idReto) {
        if (idReto == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(retos.remove(idReto)).filter(r -> r.vigente(clock.instant()));
    }
}
