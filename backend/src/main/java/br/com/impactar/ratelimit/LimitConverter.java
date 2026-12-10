package br.com.impactar.ratelimit;

import br.com.impactar.ratelimit.RateLimitProperties.Limit;

import org.springframework.boot.context.properties.ConfigurationPropertiesBinding;
import org.springframework.core.convert.converter.Converter;
import org.springframework.stereotype.Component;

/** "5/15m" -> Limit(5, 15 min) em app.rate-limit.* (inclusive nos @DefaultValue). */
@Component
@ConfigurationPropertiesBinding
public class LimitConverter implements Converter<String, Limit> {

    @Override
    public Limit convert(String source) {
        return Limit.parse(source);
    }
}
