package br.com.impactar.ratelimit;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.TimeMeter;

import br.com.impactar.ratelimit.RateLimitProperties.Limit;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Buckets em memória (Bucket4j), um por regra + chave. Saem da memória após 1 h sem uso.
 * Na AWS com várias instâncias: trocar o Caffeine por um ProxyManager do Bucket4j em Redis,
 * mantendo esta mesma interface.
 *
 * Chaves com dados pessoais (e-mail) são guardadas como SHA-256 (LGPD).
 */
@Component
public class RateLimiter {

    private static final Duration IDLE_EXPIRY = Duration.ofHours(1);
    private static final long MAX_KEYS = 200_000;

    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .expireAfterAccess(IDLE_EXPIRY)
            .maximumSize(MAX_KEYS)
            .build();

    private final TimeMeter timeMeter;
    private final boolean enabled;

    @Autowired
    public RateLimiter(RateLimitProperties properties) {
        this(properties.enabled(), TimeMeter.SYSTEM_NANOTIME);
    }

    /** Testes: relógio controlado. */
    RateLimiter(boolean enabled, TimeMeter timeMeter) {
        this.enabled = enabled;
        this.timeMeter = timeMeter;
    }

    /** Consome 1 ficha; lança RateLimitExceededException se acabou. */
    public void consume(String rule, String key, Limit limit) {
        if (!enabled || key == null || key.isBlank()) {
            return;
        }
        ConsumptionProbe probe = bucket(rule, key, limit).tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            throw new RateLimitExceededException(Duration.ofNanos(probe.getNanosToWaitForRefill()));
        }
    }

    /** Zera o contador (ex.: login com sucesso zera as tentativas daquele e-mail). */
    public void reset(String rule, String key) {
        if (key != null) {
            buckets.invalidate(cacheKey(rule, key));
        }
    }

    private Bucket bucket(String rule, String key, Limit limit) {
        // refillIntervally: janela fixa; o saldo volta inteiro ao fim do período
        return buckets.get(cacheKey(rule, key), ignored -> Bucket.builder()
                .addLimit(bandwidth -> bandwidth
                        .capacity(limit.capacity())
                        .refillIntervally(limit.capacity(), limit.period()))
                .withCustomTimePrecision(timeMeter)
                .build());
    }

    private static String cacheKey(String rule, String key) {
        return rule + ":" + sha256(key);
    }

    private static String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 indisponível.", ex);
        }
    }
}
