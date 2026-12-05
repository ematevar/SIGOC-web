package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;

import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Integración con PayPal REST v2 Sandbox usando credenciales externalizadas (CU-20 / QA-08).
 */
@Component
public class PayPalSandboxAdapter implements PasarelaPagoExternaPort {

    private static final Logger LOG = LoggerFactory.getLogger(PayPalSandboxAdapter.class);

    private final RestClient restClient;
    private final String clientId;
    private final String clientSecret;

    public PayPalSandboxAdapter(
            @Value("${sigoc.paypal.base-url:https://api-m.sandbox.paypal.com}") String baseUrl,
            @Value("${sigoc.paypal.client-id:}") String clientId,
            @Value("${sigoc.paypal.client-secret:}") String clientSecret,
            @Value("${sigoc.paypal.timeout-seconds:10}") int timeoutSeconds) {
        this.clientId = clientId == null ? "" : clientId.trim();
        this.clientSecret = clientSecret == null ? "" : clientSecret.trim();
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofSeconds(Math.max(3, timeoutSeconds)));
        rf.setReadTimeout(Duration.ofSeconds(Math.max(3, timeoutSeconds)));
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(rf)
                .build();
    }

    @Override
    public boolean estaHabilitada() {
        return !clientId.isBlank() && !clientSecret.isBlank();
    }

    @Override
    public String nombreProveedor() {
        return "PAYPAL_SANDBOX";
    }

    @Override
    public OrdenExterna crearOrden(BigDecimal montoUsd, String moneda, String referenciaComprobante,
                                   String descripcion, String returnUrl, String cancelUrl) {
        String token = obtenerTokenOAuth();
        Map<String, Object> body = Map.of(
                "intent", "CAPTURE",
                "purchase_units", List.of(Map.of(
                        "reference_id", referenciaComprobante,
                        "custom_id", firmaReferencia(referenciaComprobante, montoUsd),
                        "description", descripcion,
                        "amount", Map.of(
                                "currency_code", moneda,
                                "value", montoUsd.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString()
                        )
                )),
                "application_context", Map.of(
                        "brand_name", "SIGOC Web",
                        "user_action", "PAY_NOW",
                        "return_url", returnUrl,
                        "cancel_url", cancelUrl
                )
        );
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = restClient.post()
                    .uri("/v2/checkout/orders")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            if (resp == null || resp.get("id") == null) {
                throw new ReglaNegocioException("PayPal Sandbox no devolvió un identificador de orden.");
            }
            String id = resp.get("id").toString();
            String status = String.valueOf(resp.getOrDefault("status", "CREATED"));
            String approvalUrl = extraerLinkAprobacion(resp.get("links"));
            return new OrdenExterna(id, status, approvalUrl);
        } catch (RestClientException ex) {
            LOG.warn("PayPal rechazó la creación de la orden", ex);
            throw new ReglaNegocioException("No se pudo crear la orden en PayPal. Inténtalo nuevamente.");
        }
    }

    private String firmaReferencia(String referencia, BigDecimal monto) {
        try {
            var mac=javax.crypto.Mac.getInstance("HmacSHA256");
            mac.init(new javax.crypto.spec.SecretKeySpec(clientSecret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            String valor="SIGOC-ORDER-v1|"+referencia+"|USD|"+monto.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString();
            return java.util.HexFormat.of().formatHex(mac.doFinal(valor.getBytes(StandardCharsets.UTF_8)));
        } catch(java.security.GeneralSecurityException ex) { throw new IllegalStateException(ex); }
    }

    @Override
    public void verificarVinculoOrden(String orden, String referencia, BigDecimal montoUsd) {
        com.sigoc.sigoc_web.modules.cobranza.domain.services.IdentidadOrdenExterna.validar(orden);
        String token=obtenerTokenOAuth();
        try {
            Map<?,?> respuesta=restClient.get().uri("/v2/checkout/orders/{id}",orden)
                    .header("Authorization","Bearer "+token).retrieve().body(Map.class);
            if(respuesta==null || !orden.equals(respuesta.get("id"))
                    || !("APPROVED".equals(respuesta.get("status")) || "COMPLETED".equals(respuesta.get("status")))
                    || !(respuesta.get("purchase_units") instanceof List<?> unidades) || unidades.size()!=1
                    || !(unidades.getFirst() instanceof Map<?,?> unidad)
                    || !referencia.equals(unidad.get("reference_id"))
                    || !(unidad.get("custom_id") instanceof String firma)
                    || !java.security.MessageDigest.isEqual(firmaReferencia(referencia,montoUsd).getBytes(StandardCharsets.UTF_8),firma.getBytes(StandardCharsets.UTF_8))
                    || !(unidad.get("amount") instanceof Map<?,?> importe) || !"USD".equals(importe.get("currency_code"))
                    || new BigDecimal(String.valueOf(importe.get("value"))).compareTo(montoUsd.setScale(2,java.math.RoundingMode.HALF_UP))!=0) {
                throw new ReglaNegocioException("La orden no corresponde al comprobante/cotización. Genera una orden desde este enlace.");
            }
        } catch(RestClientException | NumberFormatException ex) {
            throw new ReglaNegocioException("No se pudo acreditar la orden; no se reservó ni se capturó el pago.");
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public ResultadoCaptura capturarOrden(String idOrdenExterna) {
        com.sigoc.sigoc_web.modules.cobranza.domain.services.IdentidadOrdenExterna.validar(idOrdenExterna);
        try {
            String token=obtenerTokenOAuth();
            Map<String,Object> respuesta=restClient.post()
                    .uri("/v2/checkout/orders/{id}/capture",idOrdenExterna.trim())
                    .header("Authorization","Bearer "+token)
                    .header("PayPal-Request-Id",java.util.UUID.nameUUIDFromBytes(("sigoc-capture:"+idOrdenExterna.trim()).getBytes(StandardCharsets.UTF_8)).toString())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of()).retrieve().body(Map.class);
            return interpretarCaptura(idOrdenExterna.trim(),respuesta);
        } catch (RestClientException | ReglaNegocioException ex) {
            return ResultadoCaptura.desconocido("No se pudo confirmar el resultado de captura; requiere revisión.");
        }
    }

    /** La evidencia definitiva procede de captures.status, no solo del estado de la orden.
     * https://developer.paypal.com/api/payments/v2/definitions/capture_status/
     */
    static ResultadoCaptura interpretarCaptura(String orden,Map<String,Object> respuesta){
        try {
            if(respuesta==null || !orden.equals(respuesta.get("id"))) return desconocida();
            if(!(respuesta.get("purchase_units") instanceof List<?> unidades) || unidades.size()!=1
                    || !(unidades.getFirst() instanceof Map<?,?> unidad)
                    || !(unidad.get("payments") instanceof Map<?,?> pagos)
                    || !(pagos.get("captures") instanceof List<?> capturas) || capturas.size()!=1
                    || !(capturas.getFirst() instanceof Map<?,?> captura)) return desconocida();
            String estado=String.valueOf(captura.get("status"));
            String id=captura.get("id") instanceof String valor && !valor.isBlank() && valor.length()<=80?valor:null;
            BigDecimal monto=null;String moneda=null;
            if(captura.get("amount") instanceof Map<?,?> importe){
                if(importe.get("value")!=null)monto=new BigDecimal(importe.get("value").toString());
                if(importe.get("currency_code") instanceof String codigo)moneda=codigo;
            }
            if("DECLINED".equals(estado) || "FAILED".equals(estado))
                return new ResultadoCaptura(false,id,monto,moneda,"Estado pasarela externa: "+estado,Resultado.RECHAZADO);
            if(!"COMPLETED".equals(estado) || !"COMPLETED".equals(respuesta.get("status"))
                    || id==null || monto==null || monto.signum()<=0 || moneda==null || moneda.length()!=3)
                return desconocida();
            return new ResultadoCaptura(true,id,monto,moneda,"COMPLETED",Resultado.APROBADO);
        }catch(IllegalArgumentException ex){return desconocida();}
    }
    private static ResultadoCaptura desconocida(){
        return ResultadoCaptura.desconocido("Respuesta incompleta o no definitiva de la pasarela; requiere revisión.");
    }

    private String obtenerTokenOAuth() {
        if (!estaHabilitada()) {
            throw new ReglaNegocioException(
                    "PayPal Sandbox no tiene credenciales configuradas (PAYPAL_CLIENT_ID / PAYPAL_CLIENT_SECRET).");
        }
        String basic = Base64.getEncoder().encodeToString(
                (clientId + ":" + clientSecret).getBytes(StandardCharsets.UTF_8));
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> resp = restClient.post()
                    .uri("/v1/oauth2/token")
                    .header("Authorization", "Basic " + basic)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("grant_type=client_credentials")
                    .retrieve()
                    .body(Map.class);
            if (resp == null || resp.get("access_token") == null) {
                throw new ReglaNegocioException("No se pudo obtener token OAuth de PayPal Sandbox.");
            }
            return resp.get("access_token").toString();
        } catch (RestClientException ex) {
            LOG.warn("PayPal rechazó la autenticación del servidor", ex);
            throw new ReglaNegocioException("El pago con PayPal no está disponible en este momento.");
        }
    }

    private String extraerLinkAprobacion(Object linksObj) {
        if (linksObj instanceof List<?> links) {
            for (Object item : links) {
                if (item instanceof Map<?, ?> link) {
                    String rel = String.valueOf(link.get("rel"));
                    if ("approve".equalsIgnoreCase(rel) || "payer-action".equalsIgnoreCase(rel)) {
                        return link.get("href") != null ? link.get("href").toString() : null;
                    }
                }
            }
        }
        return null;
    }
}
