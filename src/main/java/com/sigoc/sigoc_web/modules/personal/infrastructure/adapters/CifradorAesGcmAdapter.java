package com.sigoc.sigoc_web.modules.personal.infrastructure.adapters;

import com.sigoc.sigoc_web.modules.personal.domain.ports.out.CifradorBiometricoPort;
import com.sigoc.sigoc_web.shared.kernel.exceptions.ServicioNoDisponibleException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

/**
 * AES-256-GCM para los vectores faciales. Formato: IV (12 bytes) seguido del texto cifrado y la etiqueta.
 * La clave llega en Base64 por SIGOC_BIOMETRIA_CLAVE. Fuera de producción, si falta, se deriva una clave
 * de desarrollo; en producción la biometría queda indisponible hasta configurarla.
 */
@Component
public class CifradorAesGcmAdapter implements CifradorBiometricoPort {

    private static final Logger log = LoggerFactory.getLogger(CifradorAesGcmAdapter.class);
    private static final String TRANSFORMACION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final String SEMILLA_DESARROLLO = "sigoc-biometria-solo-desarrollo";

    private final SecretKey clave;
    private final SecureRandom aleatorio = new SecureRandom();

    @Autowired
    public CifradorAesGcmAdapter(@Value("${sigoc.biometria.clave:${SIGOC_BIOMETRIA_CLAVE:}}") String claveBase64,
                                 Environment entorno) {
        this(claveBase64, entorno.acceptsProfiles(Profiles.of("prod")));
    }

    public CifradorAesGcmAdapter(String claveBase64, boolean produccion) {
        if (claveBase64 != null && !claveBase64.isBlank()) {
            byte[] bytes = Base64.getDecoder().decode(claveBase64.trim());
            if (bytes.length != 32) {
                throw new IllegalStateException("SIGOC_BIOMETRIA_CLAVE debe ser de 32 bytes codificados en Base64.");
            }
            this.clave = new SecretKeySpec(bytes, "AES");
        } else if (produccion) {
            log.error("Falta SIGOC_BIOMETRIA_CLAVE: los endpoints biométricos responderán 503.");
            this.clave = null;
        } else {
            log.warn("SIGOC_BIOMETRIA_CLAVE no definida: se usa la clave de desarrollo, no apta para datos reales.");
            this.clave = new SecretKeySpec(sha256(SEMILLA_DESARROLLO), "AES");
        }
    }

    @Override
    public byte[] cifrar(float[] vector) {
        ByteBuffer claro = ByteBuffer.allocate(vector.length * Float.BYTES);
        for (float valor : vector) {
            claro.putFloat(valor);
        }
        byte[] iv = new byte[IV_BYTES];
        aleatorio.nextBytes(iv);
        byte[] cifrado = ejecutar(Cipher.ENCRYPT_MODE, iv, claro.array());
        return ByteBuffer.allocate(IV_BYTES + cifrado.length).put(iv).put(cifrado).array();
    }

    @Override
    public float[] descifrar(byte[] cifrado) {
        if (cifrado == null || cifrado.length <= IV_BYTES) {
            throw new ServicioNoDisponibleException("Motor biométrico no disponible: plantilla ilegible.");
        }
        byte[] claro = ejecutar(Cipher.DECRYPT_MODE, Arrays.copyOf(cifrado, IV_BYTES),
                Arrays.copyOfRange(cifrado, IV_BYTES, cifrado.length));
        ByteBuffer buffer = ByteBuffer.wrap(claro);
        float[] vector = new float[claro.length / Float.BYTES];
        for (int i = 0; i < vector.length; i++) {
            vector[i] = buffer.getFloat();
        }
        return vector;
    }

    private byte[] ejecutar(int modo, byte[] iv, byte[] datos) {
        if (clave == null) {
            throw new ServicioNoDisponibleException("Motor biométrico no disponible.");
        }
        try {
            Cipher cipher = Cipher.getInstance(TRANSFORMACION);
            cipher.init(modo, clave, new GCMParameterSpec(TAG_BITS, iv));
            return cipher.doFinal(datos);
        } catch (GeneralSecurityException ex) {
            throw new ServicioNoDisponibleException("Motor biométrico no disponible: clave de cifrado incorrecta.", ex);
        }
    }

    private static byte[] sha256(String texto) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
