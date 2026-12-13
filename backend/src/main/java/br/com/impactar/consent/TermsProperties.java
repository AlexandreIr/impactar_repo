package br.com.impactar.consent;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Versão vigente do termo de uso e privacidade (ex.: "2026-12").
 * Deve ser igual à TERMS_VERSION do front (src/content/termo-de-uso.tsx).
 */
@ConfigurationProperties(prefix = "app.terms")
public record TermsProperties(@DefaultValue("2026-12") String version) {
}
