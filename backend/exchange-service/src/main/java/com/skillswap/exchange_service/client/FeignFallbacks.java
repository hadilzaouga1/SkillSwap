package com.skillswap.exchange_service.client;

import com.skillswap.exchange_service.exception.ApiException;
import feign.FeignException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeoutException;

/**
 * Stratégies de repli (fallback) des clients Feign, déclenchées par le Circuit Breaker Resilience4j
 * (circuit ouvert, délai dépassé, service arrêté).
 *
 * Règle : une réponse HTTP du service distant (409, 404...) est une réponse métier, pas une panne :
 * on la relance telle quelle pour que ExchangeService garde exactement le même comportement.
 * Toute autre cause (circuit ouvert, timeout, connexion refusée) devient une 503 claire.
 * Jamais de fausses données pour les crédits.
 */
public final class FeignFallbacks {

    private static final Logger log = LoggerFactory.getLogger(FeignFallbacks.class);

    private FeignFallbacks() {
    }

    static RuntimeException traduire(String service, Throwable cause) {
        if (cause instanceof FeignException feign && feign.status() > 0 && feign.status() < 500) {
            return feign;
        }
        String detail = cause instanceof TimeoutException ? "délai dépassé" : cause.getClass().getSimpleName();
        log.warn("[circuit-breaker] repli pour {} : {}", service, detail);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                service + " est indisponible, veuillez réessayer plus tard");
    }

    @Component
    public static class Credit implements FallbackFactory<CreditClient> {
        @Override
        public CreditClient create(Throwable cause) {
            return new CreditClient() {
                @Override
                public CreditAvailabilityDto getAvailability(Long userId) {
                    throw traduire("credit-service", cause);
                }

                @Override
                public HoldDto reserve(HoldRequest request) {
                    throw traduire("credit-service", cause);
                }

                @Override
                public void release(Long exchangeId) {
                    throw traduire("credit-service", cause);
                }

                @Override
                public HoldDto transfer(Long exchangeId) {
                    throw traduire("credit-service", cause);
                }
            };
        }
    }

    @Component
    public static class Skill implements FallbackFactory<SkillClient> {
        @Override
        public SkillClient create(Throwable cause) {
            return id -> {
                throw traduire("skill-service", cause);
            };
        }
    }

    /** Le rappel n'est pas marqué « envoyé » : il sera retenté au prochain passage du planificateur. */
    @Component
    public static class Notification implements FallbackFactory<NotificationClient> {
        @Override
        public NotificationClient create(Throwable cause) {
            return request -> {
                throw traduire("notification-service", cause);
            };
        }
    }
}
