package com.sigoc.sigoc_web.read.reportes.application.usecases;

import com.sigoc.sigoc_web.domain.models.UsuarioSesion;
import com.sigoc.sigoc_web.read.reportes.api.FormatoExportacion;
import com.sigoc.sigoc_web.read.reportes.api.GenerarReporteInteligenteUseCase;
import com.sigoc.sigoc_web.read.reportes.api.Reporte;
import com.sigoc.sigoc_web.read.reportes.api.TipoReporteInteligente;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ClimaPort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.PlazoConsulta;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.DatosAnaliticaPort.*;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ExportadorReportePort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort;
import com.sigoc.sigoc_web.read.reportes.domain.ports.out.ModelosAnaliticosPort.*;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.support.autorizacion.api.PoliticaAcceso;

import java.time.Clock;
import java.time.Duration;
import java.util.function.LongSupplier;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Prepara los datos, llama a los modelos y redacta los resultados. Solo lee; nada se modifica. */
public final class GestionarReporteInteligente implements GenerarReporteInteligenteUseCase {

    private static final int SEMANAS = 8;
    private static final int MINIMO_REGISTROS = 20;
    private static final int MINIMO_PERSONAS = 8;
    private static final int MAXIMO_HALLAZGOS = 50;
    private static final String REVISAR = "Los casos señalados son distintos de lo habitual, no errores ni fraude confirmados: revísalos.";

    private final DatosAnaliticaPort datos;
    private final ModelosAnaliticosPort modelos;
    private final ClimaPort clima;
    private final ExportadorReportePort exportador;
    private final Clock reloj;
    private final Duration tiempoMaximo;
    private final LongSupplier nanosegundos;

    public GestionarReporteInteligente(DatosAnaliticaPort datos, ModelosAnaliticosPort modelos, ClimaPort clima,
                                       ExportadorReportePort exportador, Clock reloj) {
        this(datos, modelos, clima, exportador, reloj, Duration.ofSeconds(30), System::nanoTime);
    }

    public GestionarReporteInteligente(DatosAnaliticaPort datos, ModelosAnaliticosPort modelos, ClimaPort clima,
                                       ExportadorReportePort exportador, Clock reloj, Duration tiempoMaximo,
                                       LongSupplier nanosegundos) {
        if (tiempoMaximo.isZero() || tiempoMaximo.isNegative()) throw new IllegalArgumentException("Plazo inválido");
        this.tiempoMaximo = tiempoMaximo;
        this.nanosegundos = nanosegundos;
        this.datos = datos;
        this.modelos = modelos;
        this.clima = clima;
        this.exportador = exportador;
        this.reloj = reloj;
    }

    @Override
    public Resultado generar(UsuarioSesion actor, TipoReporteInteligente tipo) {
        PoliticaAcceso.verificar(actor, PoliticaAcceso.Permiso.GENERAR_REPORTES);
        if (tipo == null) {
            throw new ReglaNegocioException("Especifica el tipo de reporte.");
        }
        LocalDate hoy = LocalDate.now(reloj);
        PlazoConsulta plazo = new PlazoConsulta(tiempoMaximo, nanosegundos);
        return switch (tipo) {
            case RIESGO_ATRASO -> riesgoAtraso(hoy, plazo);
            case ABASTECIMIENTO -> abastecimiento(hoy, plazo);
            case ANOMALIAS -> anomalias(hoy, plazo);
            case FLUJO_CAJA -> flujoCaja(hoy, plazo);
            case PERSONAL -> personal(hoy, plazo);
        };
    }

    @Override
    public byte[] exportar(UsuarioSesion actor, TipoReporteInteligente tipo, FormatoExportacion formato) {
        if (formato == null) {
            throw new ReglaNegocioException("Especifica el formato de exportación.");
        }
        return exportador.exportar(generar(actor, tipo).reporte(), formato);
    }

    // ---------- 1. Riesgo de atraso (Random Forest + clima) ----------

    private Resultado riesgoAtraso(LocalDate hoy, PlazoConsulta plazo) {
        List<AvanceObra> obras = datos.obrasEnCurso(hoy).stream().filter(o -> !hoy.isBefore(o.inicio())).toList();
        Map<Integer, ClimaPort.Pronostico> lluvias = new HashMap<>();
        Map<Integer, double[]> factores = new LinkedHashMap<>();
        List<FactoresObra> pedido = new ArrayList<>();
        PlazoConsulta plazoClima = new PlazoConsulta(Duration.ofSeconds(5), nanosegundos);
        for (AvanceObra o : obras) {
            long diasPlanificados = Math.max(1, ChronoUnit.DAYS.between(o.inicio(), o.fin()));
            double tiempo = (double) ChronoUnit.DAYS.between(o.inicio(), hoy) / diasPlanificados;
            double planificado = o.avancePlanificadoPct() / 100.0;
            double brecha = Math.max(-1, Math.min(1, planificado - o.avancePct() / 100));
            double asistencia = o.asistencia() == null ? 0.85 : o.asistencia();
            Duration tiempoClima = plazoClima.restante().compareTo(plazo.restante()) < 0
                    ? plazoClima.restante() : plazo.restante();
            if (!tiempoClima.isZero()) {
                clima.lluviaProximaSemana(o.ubicacion(), tiempoClima).ifPresent(p -> lluvias.put(o.idObra(), p));
            }
            double lluvia = lluvias.containsKey(o.idObra()) ? lluvias.get(o.idObra()).diasConLluvia() : 0;
            factores.put(o.idObra(), new double[]{planificado, brecha, asistencia, lluvia});
            if (o.planCompleto()) pedido.add(new FactoresObra(String.valueOf(o.idObra()), Math.min(1.5, tiempo), brecha, asistencia, lluvia));
        }
        Map<String, Double> probabilidades = pedido.isEmpty() ? Map.of() : modelos.riesgoAtraso(pedido, restante(plazo));
        Map<Integer, Double> riesgos = new HashMap<>();
        for (AvanceObra obra : obras) {
            Double p = probabilidades == null ? null : probabilidades.get(String.valueOf(obra.idObra()));
            if (p != null && Double.isFinite(p) && p >= 0 && p <= 1) riesgos.put(obra.idObra(), p);
        }
        List<List<Object>> filas = new ArrayList<>();
        obras.stream()
                .sorted(Comparator.comparingDouble((AvanceObra o) ->
                        riesgos.getOrDefault(o.idObra(), Double.POSITIVE_INFINITY)).reversed())
                .forEach(o -> {
                    double[] f = factores.get(o.idObra());
                    Double p = riesgos.get(o.idObra());
                    ClimaPort.Pronostico lluvia = lluvias.get(o.idObra());
                    filas.add(List.of(o.nombre(), redondear(f[0] * 100), redondear(o.avancePct()),
                            o.asistencia() == null ? "Sin registros" : redondear(f[2] * 100),
                            lluvia == null ? "Sin datos" : lluvia.diasConLluvia() + " (" + lluvia.lugar() + ")",
                            p == null ? "Sin resultado" : redondear(p * 100),
                            p == null ? "Sin resultado" : p >= 0.66 ? "Alto" : p >= 0.33 ? "Medio" : "Bajo",
                            p == null ? "Revisar la obra y reintentar la evaluación; no hay una estimación válida." : recomendar(p, f)));
                });
        List<String> notas = new ArrayList<>(List.of(
                "Modelo experimental Random Forest entrenado con datos sintéticos: no es una probabilidad calibrada ni demuestra precisión sobre obras reales.",
                "Sin registros de asistencia se asume 85 %; sin clima, cero días de lluvia.",
                "Datos meteorológicos: Open-Meteo.com (CC BY 4.0). Solo se envía el nombre de la ciudad."));
        if (riesgos.size() < obras.size()) {
            notas.add("Hay " + (obras.size() - riesgos.size()) + " obras sin resultado válido: se muestran primero y no se clasifican como riesgo bajo.");
        }
        return new Resultado(new Reporte("Riesgo de atraso (experimental: datos sintéticos; clima Open-Meteo)",
                List.of("Obra", "Avance planificado (%)", "Avance ejecutado (%)", "Asistencia 30 días (%)",
                        "Días de lluvia (7 días)", "Riesgo (%)", "Nivel", "Recomendación"), filas),
                notas);
    }

    private static String recomendar(double riesgo, double[] f) {
        if (riesgo < 0.33) return "Continuar el seguimiento habitual.";
        if (f[1] >= 0.1) return "Revisar el cronograma y reforzar las partidas atrasadas.";
        if (f[2] < 0.75) return "Verificar la asistencia de la cuadrilla.";
        if (f[3] >= 4) return "Programar trabajos protegidos de la lluvia.";
        return "Revisar la obra con el residente.";
    }

    // ---------- 2. Abastecimiento (regresión de demanda) ----------

    private Resultado abastecimiento(LocalDate hoy, PlazoConsulta plazo) {
        LocalDate desde = hoy.minusDays(SEMANAS * 7L - 1);
        Map<Integer, ConsumoStock> materiales = new LinkedHashMap<>();
        Map<Integer, double[]> semanas = new HashMap<>();
        for (ConsumoStock c : datos.consumosPorMaterial(desde, hoy)) {
            materiales.putIfAbsent(c.idMaterial(), c);
            double[] serie = semanas.computeIfAbsent(c.idMaterial(), id -> new double[SEMANAS]);
            if (c.fecha() != null) {
                int semana = (int) (ChronoUnit.DAYS.between(desde, c.fecha()) / 7);
                if (semana >= 0 && semana < SEMANAS) serie[semana] += c.cantidad();
            }
        }
        List<Muestra> series = materiales.keySet().stream()
                .filter(id -> Arrays.stream(semanas.get(id)).filter(v -> v > 0).count() >= 3)
                .map(id -> new Muestra(String.valueOf(id), semanas.get(id))).toList();
        Map<String, Tendencia> tendencias = series.isEmpty() ? Map.of() : modelos.tendencias(series, 4, restante(plazo));
        List<List<Object>> filas = new ArrayList<>();
        for (ConsumoStock m : materiales.values()) {
            Tendencia t = tendencias.get(String.valueOf(m.idMaterial()));
            if (t == null) {
                if (m.stock() <= m.stockMinimo()) {
                    filas.add(List.of(m.material(), m.unidad(), redondear(m.stock()), "Sin historial", "Sin historial",
                            redondear(Math.max(0, m.stockMinimo() - m.stock())), "Reponer hasta el mínimo"));
                }
                continue;
            }
            double demanda = Arrays.stream(t.pronostico()).sum();
            double porSemana = demanda / t.pronostico().length;
            double cobertura = porSemana <= 0 ? Double.POSITIVE_INFINITY : m.stock() / porSemana;
            double comprar = Math.max(0, demanda + m.stockMinimo() - m.stock());
            String accion = cobertura < 1 ? "Comprar de inmediato" : cobertura < 4 && comprar > 0 ? "Programar compra"
                    : comprar > 0 ? "Vigilar" : "Stock suficiente";
            filas.add(List.of(m.material(), m.unidad(), redondear(m.stock()), redondear(demanda),
                    Double.isInfinite(cobertura) ? "Sin demanda" : redondear(cobertura), redondear(comprar), accion));
        }
        return new Resultado(new Reporte("Abastecimiento: demanda proyectada a 4 semanas",
                List.of("Material", "Unidad", "Stock actual", "Demanda 4 semanas", "Cobertura (semanas)",
                        "Compra sugerida", "Acción"), filas),
                List.of("Tendencia lineal sobre el consumo de las últimas 8 semanas; no considera estacionalidad.",
                        "Requiere consumo en al menos 3 semanas. La compra sugerida cubre la demanda y el stock mínimo."));
    }

    // ---------- 3. Anomalías de compras y consumos (Isolation Forest) ----------

    private Resultado anomalias(LocalDate hoy, PlazoConsulta plazo) {
        LocalDate desde = hoy.minusDays(180);
        List<List<Object>> filas = new ArrayList<>();
        List<String> notas = new ArrayList<>();
        notas.add("Isolation Forest sobre los últimos 180 días, comparando cada registro con la mediana de su material.");
        notas.add(REVISAR);

        List<Compra> compras = datos.compras(desde, hoy);
        Map<Integer, Double> cantidadCompra = medianas(compras, Compra::idMaterial, Compra::cantidad);
        Map<Integer, Double> precio = medianas(compras, Compra::idMaterial, Compra::precio);
        agregarAnomalias(filas, notas, "compras", compras, Compra::idDetalle,
                c -> new double[]{relacion(c.cantidad(), cantidadCompra.get(c.idMaterial())),
                        relacion(c.precio(), precio.get(c.idMaterial()))},
                (c, a) -> List.of("Compra", c.fecha().toString(), c.comprobante(), c.material(),
                        redondear(c.cantidad()), redondear(c.precio()), redondear(a.puntaje() * 100),
                        a.variable() == 0 ? "Cantidad inusual" : "Precio inusual"), plazo);

        List<Consumo> consumos = datos.consumos(desde, hoy);
        Map<Integer, Double> cantidadConsumo = medianas(consumos, Consumo::idMaterial, Consumo::cantidad);
        agregarAnomalias(filas, notas, "consumos", consumos, Consumo::idConsumo,
                c -> new double[]{relacion(c.cantidad(), cantidadConsumo.get(c.idMaterial())),
                        c.fecha().getDayOfWeek().getValue() == 7 ? 1 : 0},
                (c, a) -> List.of("Consumo", c.fecha().toString(), c.obra(), c.material(),
                        redondear(c.cantidad()), "—", redondear(a.puntaje() * 100),
                        a.variable() == 0 ? "Cantidad inusual" : "Registrado en domingo"), plazo);

        filas.sort(Comparator.comparingDouble((List<Object> f) -> (Double) f.get(6)).reversed());
        return new Resultado(new Reporte("Anomalías de compras y consumos (para revisión)",
                List.of("Tipo", "Fecha", "Comprobante u obra", "Material", "Cantidad", "Precio unitario",
                        "Puntaje (0-100)", "Motivo"), filas.stream().limit(MAXIMO_HALLAZGOS).toList()), notas);
    }

    private <T> void agregarAnomalias(List<List<Object>> filas, List<String> notas, String que, List<T> registros,
                                      Function<T, Integer> id, Function<T, double[]> variables,
                                      java.util.function.BiFunction<T, Anomalia, List<Object>> fila, PlazoConsulta plazo) {
        if (registros.size() < MINIMO_REGISTROS) {
            notas.add("Datos insuficientes de " + que + ": hay " + registros.size() + " y se necesitan " + MINIMO_REGISTROS + ".");
            return;
        }
        Map<String, T> porId = registros.stream()
                .collect(Collectors.toMap(r -> String.valueOf(id.apply(r)), Function.identity()));
        Anomalias resultado = modelos.anomalias(registros.stream()
                .map(r -> new Muestra(String.valueOf(id.apply(r)), variables.apply(r))).toList(), restante(plazo));
        for (Anomalia a : resultado.resultados()) {
            T registro = porId.get(a.id());
            if (a.atipico() && registro != null) filas.add(fila.apply(registro, a));
        }
    }

    private static <T> Map<Integer, Double> medianas(List<T> registros, Function<T, Integer> material,
                                                     java.util.function.ToDoubleFunction<T> valor) {
        return registros.stream().collect(Collectors.groupingBy(material)).entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey,
                        e -> mediana(e.getValue().stream().mapToDouble(valor).toArray())));
    }

    private static double mediana(double[] valores) {
        Arrays.sort(valores);
        int n = valores.length;
        return n == 0 ? 0 : n % 2 == 1 ? valores[n / 2] : (valores[n / 2 - 1] + valores[n / 2]) / 2;
    }

    /** Logaritmo de la relación con la mediana: el doble y la mitad pesan igual. */
    private static double relacion(double valor, double mediana) {
        return valor > 0 && mediana > 0 ? Math.log(valor / mediana) : 0;
    }

    // ---------- 4. Flujo de caja (regresión) ----------

    private Resultado flujoCaja(LocalDate hoy, PlazoConsulta plazo) {
        YearMonth actual = YearMonth.from(hoy);
        LocalDate desde = actual.minusMonths(12).atDay(1);
        List<Movimiento> movimientos = datos.movimientosCaja(desde, actual.atDay(1).minusDays(1));
        List<String> notas = new ArrayList<>();
        notas.add("Ingresos y egresos registrados de meses completos; el mes en curso no se incluye.");
        List<List<Object>> filas = new ArrayList<>();
        YearMonth primero = movimientos.stream().map(m -> YearMonth.from(m.fecha())).min(Comparator.naturalOrder())
                .orElse(actual);
        int meses = (int) ChronoUnit.MONTHS.between(primero, actual);
        double[] ingresos = new double[meses];
        double[] egresos = new double[meses];
        for (Movimiento m : movimientos) {
            int i = (int) ChronoUnit.MONTHS.between(primero, YearMonth.from(m.fecha()));
            (m.ingreso() ? ingresos : egresos)[i] += m.monto();
        }
        for (int i = 0; i < meses; i++) {
            filas.add(filaCaja(primero.plusMonths(i), "Registrado", ingresos[i], egresos[i]));
        }
        if (meses < 3) {
            notas.add("Datos insuficientes para proyectar: se necesitan al menos 3 meses completos.");
        } else {
            Map<String, Tendencia> t = modelos.tendencias(
                    List.of(new Muestra("ingresos", ingresos), new Muestra("egresos", egresos)), 3, restante(plazo));
            for (int h = 0; h < 3; h++) {
                filas.add(filaCaja(actual.plusMonths(h), "Proyectado",
                        t.get("ingresos").pronostico()[h], t.get("egresos").pronostico()[h]));
            }
            notas.add("Proyección lineal desde el mes en curso: es una tendencia, no un compromiso de cobro.");
        }
        return new Resultado(new Reporte("Flujo de caja registrado y proyectado (S/)",
                List.of("Mes", "Tipo", "Ingresos", "Egresos", "Saldo", "Alerta"), filas), notas);
    }

    private static List<Object> filaCaja(YearMonth mes, String tipo, double ingresos, double egresos) {
        return List.of(mes.toString(), tipo, redondear(ingresos), redondear(egresos), redondear(ingresos - egresos),
                ingresos < egresos ? "Déficit" : "—");
    }

    // ---------- 5. Personal y productividad (Isolation Forest) ----------

    private Resultado personal(LocalDate hoy, PlazoConsulta plazo) {
        List<Persona> personas = datos.personal(hoy.minusDays(60), hoy).stream()
                .filter(p -> p.registros() > 0).toList();
        List<String> notas = new ArrayList<>();
        notas.add("Isolation Forest sobre 60 días: asistencia y registros se evalúan separados de la producción.");
        notas.add("Producción por día con registro, comparada solo dentro del mismo cargo, partida y unidad; mínimo 8 trabajadores por grupo.");
        notas.add("No mide rendimiento por hora ni ajusta la complejidad del trabajo. La ausencia de producción no equivale a producción cero.");
        notas.add(REVISAR + " No debe usarse por sí solo para decidir sobre una persona.");
        List<List<Object>> filas = new ArrayList<>();
        if (personas.size() < MINIMO_PERSONAS) {
            notas.add("Datos insuficientes: hay " + personas.size() + " trabajadores con asistencia y se necesitan "
                    + MINIMO_PERSONAS + ".");
        } else {
            Map<String, Persona> porId = personas.stream()
                    .collect(Collectors.toMap(p -> String.valueOf(p.idEmpleado()), Function.identity()));
            Anomalias resultado = modelos.anomalias(personas.stream().map(p -> new Muestra(
                    String.valueOf(p.idEmpleado()), new double[]{
                    (double) p.asistencias() / p.registros(),
                    p.registros()})).toList(), restante(plazo));
            resultado.resultados().stream().filter(Anomalia::atipico)
                    .sorted(Comparator.comparingDouble(Anomalia::puntaje).reversed())
                    .limit(MAXIMO_HALLAZGOS)
                    .forEach(a -> {
                        Persona p = porId.get(a.id());
                        if (p == null) return;
                        filas.add(List.of(p.nombre(), p.cargo(), "—", "—", p.registros(),
                                redondear(100.0 * p.asistencias() / p.registros()),
                                "—",
                                redondear(a.puntaje() * 100),
                                a.variable() == 0 ? "Asistencia distinta" : "Cantidad de registros distinta"));
                    });
        }
        agregarProduccionPersonal(personas, datos.produccionPersonal(hoy.minusDays(60), hoy), filas, notas, plazo);
        filas.sort(Comparator.comparingDouble((List<Object> fila) -> (Double) fila.get(7)).reversed());
        return new Resultado(new Reporte("Personal: casos a verificar",
                List.of("Trabajador", "Cargo", "Partida", "Unidad", "Registros", "Asistencia (%)", "Producción por día con registro",
                        "Puntaje (0-100)", "Motivo"), filas.stream().limit(MAXIMO_HALLAZGOS).toList()), notas);
    }

    private record GrupoProduccion(String cargo, int idPartida, String unidad) { }

    private void agregarProduccionPersonal(List<Persona> personas, List<ProduccionPersona> producciones,
                                           List<List<Object>> filas, List<String> notas, PlazoConsulta plazo) {
        Map<Integer, Persona> porEmpleado = personas.stream()
                .collect(Collectors.toMap(Persona::idEmpleado, Function.identity()));
        Map<GrupoProduccion, List<ProduccionPersona>> grupos = producciones.stream()
                .filter(p -> porEmpleado.containsKey(p.idEmpleado()) && p.dias() > 0
                        && Double.isFinite(p.cantidad()) && p.cantidad() > 0
                        && p.unidad() != null && !p.unidad().isBlank())
                .collect(Collectors.groupingBy(p -> new GrupoProduccion(porEmpleado.get(p.idEmpleado()).cargo(),
                        p.idPartida(), p.unidad()), LinkedHashMap::new, Collectors.toList()));
        int insuficientes = 0;
        for (var entrada : grupos.entrySet()) {
            List<ProduccionPersona> grupo = entrada.getValue();
            if (grupo.stream().map(ProduccionPersona::idEmpleado).distinct().count() < MINIMO_PERSONAS) {
                insuficientes++;
                continue;
            }
            double mediana = mediana(grupo.stream().mapToDouble(p -> p.cantidad() / p.dias()).toArray());
            Map<String, ProduccionPersona> porId = grupo.stream()
                    .collect(Collectors.toMap(p -> String.valueOf(p.idEmpleado()), Function.identity()));
            Anomalias resultado = modelos.anomalias(grupo.stream().map(p -> new Muestra(
                    String.valueOf(p.idEmpleado()), new double[]{relacion(p.cantidad() / p.dias(), mediana)})).toList(), restante(plazo));
            for (Anomalia a : resultado.resultados()) {
                ProduccionPersona produccion = porId.get(a.id());
                if (!a.atipico() || produccion == null) continue;
                Persona persona = porEmpleado.get(produccion.idEmpleado());
                filas.add(List.of(persona.nombre(), persona.cargo(), produccion.partida(), produccion.unidad(),
                        persona.registros(), redondear(100.0 * persona.asistencias() / persona.registros()),
                        redondear(produccion.cantidad() / produccion.dias()), redondear(a.puntaje() * 100),
                        "Producción distinta en el mismo cargo, partida y unidad"));
            }
        }
        if (grupos.isEmpty()) notas.add("Sin producción comparable registrada; no se calculan anomalías de producción.");
        if (insuficientes > 0) notas.add("Datos insuficientes en " + insuficientes
                + " grupos de producción: se necesitan al menos 8 trabajadores del mismo cargo, partida y unidad.");
    }

    private static Duration restante(PlazoConsulta plazo) {
        Duration restante = plazo.restante();
        if (restante.isZero()) throw new ServicioNoDisponibleException(
                "La evaluación agotó su tiempo de espera. Intenta de nuevo más tarde.");
        return restante;
    }

    private static double redondear(double valor) {
        return Math.round(valor * 100.0) / 100.0;
    }
}
