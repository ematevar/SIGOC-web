package com.sigoc.sigoc_web.modules.cobranza.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.OrigenIntentoPagoPort;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
@Component
public final class OrigenIntentoPagoHttpAdapter implements OrigenIntentoPagoPort {
    public String clave() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos)) return "INTERNO";
        try {
            return java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256")
                    .digest((atributos.getRequest().getRemoteAddr()+"|"+atributos.getRequest().getSession(true).getId())
                            .getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch(java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
}
