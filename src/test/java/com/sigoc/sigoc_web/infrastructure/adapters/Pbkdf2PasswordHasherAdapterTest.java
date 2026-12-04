package com.sigoc.sigoc_web.infrastructure.adapters;
import com.sigoc.sigoc_web.modules.identidad.infrastructure.adapters.Pbkdf2PasswordHasherAdapter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Pbkdf2PasswordHasherAdapterTest {

    private final Pbkdf2PasswordHasherAdapter hasher = new Pbkdf2PasswordHasherAdapter();

    @Test
    void hashYVerificacionCompatiblesConDesktopYOwasp600k() {
        String h = hasher.hash("ClaveSegura123");
        assertTrue(h.startsWith("PBKDF2$600000$"));
        assertTrue(hasher.verificar("ClaveSegura123", h));
        assertFalse(hasher.verificar("Otra", h));
        assertFalse(hasher.esClaveInicial(h));
    }

    @Test
    void reconoceHashSembrado() {
        String sembrado = "PBKDF2$600000$U0lHT0MtREVNT1NUUkFDSU9OLVNBTFQ=$" + java.util.Base64.getEncoder().encodeToString(new byte[32]);
        assertTrue(hasher.esClaveInicial(sembrado));
        assertFalse(hasher.verificar("x", "texto-plano"));
    }
}
