package com.sigoc.sigoc_web.modules.identidad.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.core.annotation.Order;
import org.springframework.core.Ordered;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.time.Clock;
import java.util.LinkedHashMap;

/** Límite por conexión/origen; memoria acotada para el monolito de una instancia. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public final class LimiteSolicitudesPublicasFilter extends OncePerRequestFilter {
    private static final long VENTANA_MS=60_000;
    private static final int MAX_ORIGENES=10_000;
    private final Clock clock;
    private final LinkedHashMap<String,Ventana> ventanas=new LinkedHashMap<>();
    private static final class Ventana {
        final long inicio;
        int usadas;
        Ventana(long inicio){this.inicio=inicio;}
    }
    public LimiteSolicitudesPublicasFilter(Clock clock){this.clock=clock;}
    private synchronized boolean permitir(String clave,int limite){
        long ahora=clock.millis();
        while(!ventanas.isEmpty()){
            var primera=ventanas.entrySet().iterator().next();
            if(ahora-primera.getValue().inicio<VENTANA_MS)break;
            ventanas.remove(primera.getKey());
        }
        Ventana v=ventanas.get(clave);
        if(v==null){
            if(ventanas.size()>=MAX_ORIGENES)return false;
            v=new Ventana(ahora);ventanas.put(clave,v);
        }
        if(v.usadas>=limite)return false;
        v.usadas++;return true;
    }
    @Override
    protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain)
            throws ServletException,IOException {
        String ruta=request.getRequestURI().substring(request.getContextPath().length());
        boolean auth=ruta.equals("/api/auth/login")||ruta.equals("/api/auth/captcha");
        // Cada lectura con IA consume cuota externa: límite más estricto.
        boolean ia=ruta.startsWith("/api/ia/");
        // Generar enlaces o enviar pruebas por Telegram tambien consume cuota externa.
        boolean avisos=ruta.startsWith("/api/notificaciones/")&&"POST".equals(request.getMethod());
        // Cada reporte inteligente consulta modelos y la API de clima.
        boolean analitica=ruta.startsWith("/api/reportes-inteligentes");
        if((auth||ia||avisos||analitica||ruta.startsWith("/api/public/"))
                &&!permitir(request.getRemoteAddr()+"|"+(auth?"auth":ia?"ia":avisos?"avisos":analitica?"analitica":"pago"),
                auth?120:ia||avisos?10:analitica?30:60)){
            response.setStatus(429);response.setHeader("Retry-After","60");
            response.setContentType("application/json");response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"mensaje\":\"Demasiadas solicitudes desde este origen. Espera un minuto.\"}");
            return;
        }
        chain.doFilter(request,response);
    }
}
