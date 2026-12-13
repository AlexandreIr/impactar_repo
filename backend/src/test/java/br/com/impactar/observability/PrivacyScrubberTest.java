package br.com.impactar.observability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

class PrivacyScrubberTest {

    @Test
    void masksEmailsJwtsAndSecretParams() {
        String text = "Falha para ana.souza@educacao.sp.gov.br em "
                + "https://impactar.com.br/redefinir-senha?token=abc123XYZ&x=1 com eyJhbGci.eyJzdWIi.c2lnbmF0dXJl";

        String scrubbed = PrivacyScrubber.scrub(text);

        assertFalse(scrubbed.contains("ana.souza"));
        assertFalse(scrubbed.contains("abc123XYZ"));
        assertFalse(scrubbed.contains("eyJzdWIi"));
        assertEquals("Falha para [email] em https://impactar.com.br/redefinir-senha?token=[Filtered]&x=1 com [jwt]",
                scrubbed);
    }

    @Test
    void keepsOrdinaryTextAndNulls() {
        assertEquals("Curso 123 publicado", PrivacyScrubber.scrub("Curso 123 publicado"));
        assertNull(PrivacyScrubber.scrub(null));
    }
}
