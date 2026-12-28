package ma.gmao.gateway.filter;

import java.net.ConnectException;
import java.net.NoRouteToHostException;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;

/**
 * Un service arrêté reste quelques secondes dans l'annuaire : la connexion échoue alors. La réponse est 503, comme pour
 * un service absent de l'annuaire, et non 500.
 */
@Component
public class ServiceInjoignableFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange echange, GatewayFilterChain suite) {
        return suite.filter(echange).onErrorMap(
                erreur -> erreur instanceof ConnectException || erreur instanceof NoRouteToHostException,
                erreur -> new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service injoignable", erreur));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
