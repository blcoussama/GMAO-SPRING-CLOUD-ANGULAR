package ma.gmao.stock.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Active @Retryable : une transaction refusée par le verrou optimiste du stock est relancée. */
@Configuration
@EnableResilientMethods
public class RelanceConfig {
}
