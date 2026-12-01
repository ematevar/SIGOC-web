package com.sigoc.sigoc_web.modules.cobranza.application.usecases;
import com.sigoc.sigoc_web.modules.cobranza.domain.exceptions.DiscrepanciaCapturaException;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ReglaNegocioException;
import com.sigoc.sigoc_web.modules.cobranza.domain.models.TentativaCaptura;
import com.sigoc.sigoc_web.modules.cobranza.api.RecuperarCapturaUseCase.*;
import com.sigoc.sigoc_web.modules.cobranza.domain.ports.out.PasarelaPagoExternaPort.*;
import java.math.BigDecimal;
import java.security.*;
import java.util.*;
/** Valida el manifiesto y los bytes; la procedencia del proveedor se comprueba en el runbook. */
public final class ValidacionEvidenciaCaptura {
    private ValidacionEvidenciaCaptura(){}
    public static ResultadoCaptura validar(TentativaCaptura t,Evidencia e){
        if(e==null || e.resultado()==null || !texto(e.referencia(),200))throw new ReglaNegocioException("Falta evidencia trazable del proveedor.");
        byte[] documento=e.documentoProveedor();
        if(documento==null || documento.length==0 || documento.length>2*1024*1024 || e.huellaSha256()==null
                || !e.huellaSha256().matches("(?i)[0-9a-f]{64}"))throw new ReglaNegocioException("Faltan documento y huella SHA-256 verificable.");
        try{
            String calculada=HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(documento));
            if(!calculada.equalsIgnoreCase(e.huellaSha256()))throw discrepancia("La huella no corresponde a los bytes de evidencia.");
        }catch(NoSuchAlgorithmException ex){throw new IllegalStateException(ex);}
        if(!texto(e.proveedor(),30) || !texto(e.orden(),80) || !t.proveedor().equals(e.proveedor().trim()) || !t.idOrdenExterna().equals(e.orden().trim()))
            throw discrepancia("La evidencia pertenece a otro proveedor u orden.");
        if(e.moneda()!=null && !"USD".equalsIgnoreCase(e.moneda()))throw discrepancia("La moneda de evidencia difiere del snapshot.");
        if(e.monto()!=null && (e.monto().signum()<=0 || e.monto().stripTrailingZeros().scale()>2
                || e.monto().subtract(t.montoUsd()).abs().compareTo(new BigDecimal("0.02"))>0))throw discrepancia("El importe de evidencia difiere del snapshot.");
        if(e.resultado()==ResultadoProveedor.DESCONOCIDO)return ResultadoCaptura.desconocido("Evidencia supervisada sin resultado definitivo.");
        if(e.monto()==null || e.moneda()==null)throw discrepancia("Un resultado definitivo requiere importe y moneda comprobados.");
        if(e.resultado()==ResultadoProveedor.APROBADO && !texto(e.captura(),80))throw discrepancia("Falta identidad verificable de captura aprobada.");
        if(e.captura()!=null && !texto(e.captura(),80))throw discrepancia("Identidad de captura invalida.");
        return new ResultadoCaptura(e.resultado()==ResultadoProveedor.APROBADO,e.captura()==null?null:e.captura().trim(),e.monto(),e.moneda(),
                "Resolucion supervisada: "+e.resultado(),e.resultado()==ResultadoProveedor.APROBADO?Resultado.APROBADO:Resultado.RECHAZADO);
    }
    private static boolean texto(String s,int max){return s!=null && !s.isBlank() && s.length()<=max && s.chars().noneMatch(Character::isISOControl);}
    private static DiscrepanciaCapturaException discrepancia(String s){return new DiscrepanciaCapturaException(s+" Mantener reserva y escalar a GERENTE.");}
}
