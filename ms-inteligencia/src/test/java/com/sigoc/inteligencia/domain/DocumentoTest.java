package com.sigoc.inteligencia.domain;

import com.sigoc.inteligencia.domain.exception.DocumentoInvalidoException;
import com.sigoc.inteligencia.domain.model.Documento;
import com.sigoc.inteligencia.domain.model.TipoDocumento;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DocumentoTest {

    static final byte[] JPG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0};
    static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0};
    static final byte[] PDF = "%PDF-1.7 ...".getBytes(StandardCharsets.US_ASCII);
    static final byte[] WEBP = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 0};

    @Test
    void reconoceElFormatoPorSuFirmaYNoPorElNombre() {
        assertThat(Documento.de(JPG, 100).tipo()).isEqualTo(TipoDocumento.JPEG);
        assertThat(Documento.de(PNG, 100).tipo()).isEqualTo(TipoDocumento.PNG);
        assertThat(Documento.de(PDF, 100).tipo()).isEqualTo(TipoDocumento.PDF);
        assertThat(Documento.de(WEBP, 100).tipo()).isEqualTo(TipoDocumento.WEBP);
    }

    @Test
    void rechazaArchivoVacioGrandeODeOtroFormato() {
        assertThatThrownBy(() -> Documento.de(new byte[0], 100))
                .isInstanceOf(DocumentoInvalidoException.class);
        assertThatThrownBy(() -> Documento.de(JPG, 3))
                .isInstanceOf(DocumentoInvalidoException.class).hasMessageContaining("tamaño máximo");
        assertThatThrownBy(() -> Documento.de("<html>hola</html>".getBytes(StandardCharsets.UTF_8), 100))
                .isInstanceOf(DocumentoInvalidoException.class).hasMessageContaining("Formato no admitido");
    }

    @Test
    void guardaUnaCopiaParaQueNadieLaModifiqueDesdeAfuera() {
        byte[] original = JPG.clone();
        Documento d = Documento.de(original, 100);
        original[0] = 0;

        assertThat(d.contenido()[0]).isEqualTo((byte) 0xFF);
    }
}
