package com.yashsomani.secure_file_transfer.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;

/**
 * Registers the Google OAuth2 client only when real client credentials are supplied
 * via {@code GOOGLE_CLIENT_ID} and {@code GOOGLE_CLIENT_SECRET} (or {@code app.oauth2.google.*}),
 * allowing the application and test suite to start cleanly without OAuth secrets configured.
 */
@Configuration
public class OAuth2Config {

    @Bean
    @ConditionalOnMissingBean(ClientRegistrationRepository.class)
    @Conditional(GoogleOAuthConfiguredCondition.class)
    public ClientRegistrationRepository googleClientRegistrationRepository(Environment env) {
        String clientId = resolveProperty(env, "app.oauth2.google.client-id", "GOOGLE_CLIENT_ID");
        String clientSecret = resolveProperty(env, "app.oauth2.google.client-secret", "GOOGLE_CLIENT_SECRET");

        ClientRegistration google = CommonOAuth2Provider.GOOGLE
                .getBuilder("google")
                .clientId(clientId)
                .clientSecret(clientSecret)
                .scope("openid", "profile", "email")
                .build();

        return new InMemoryClientRegistrationRepository(google);
    }

    static String resolveProperty(Environment env, String primaryKey, String fallbackKey) {
        String primary = env.getProperty(primaryKey, "");
        if (isUsable(primary)) {
            return primary.trim();
        }
        String fallback = env.getProperty(fallbackKey, "");
        return isUsable(fallback) ? fallback.trim() : "";
    }

    private static boolean isUsable(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        return !trimmed.isEmpty() && !trimmed.startsWith("CHANGE_ME");
    }

    static class GoogleOAuthConfiguredCondition implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            Environment env = context.getEnvironment();
            String clientId = resolveProperty(env, "app.oauth2.google.client-id", "GOOGLE_CLIENT_ID");
            String clientSecret = resolveProperty(env, "app.oauth2.google.client-secret", "GOOGLE_CLIENT_SECRET");
            return !clientId.isEmpty() && !clientSecret.isEmpty();
        }
    }
}
