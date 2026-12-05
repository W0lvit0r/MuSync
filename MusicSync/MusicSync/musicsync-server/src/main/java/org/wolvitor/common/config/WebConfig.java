package org.wolvitor.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.wolvitor.common.JwtInterceptor;
import org.wolvitor.common.auth.CurrentUserArgumentResolver;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final CurrentUserArgumentResolver currentUserArgumentResolver;
    private final String[] allowedOrigins;

    public WebConfig(JwtInterceptor jwtInterceptor,
                     CurrentUserArgumentResolver currentUserArgumentResolver,
                     @Value("${musicsync.cors.allowed-origins:" + CorsDefaults.ORIGINS + "}") String[] allowedOrigins) {
        this.jwtInterceptor = jwtInterceptor;
        this.currentUserArgumentResolver = currentUserArgumentResolver;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // Auth uses a Bearer header, not cookies, so credentials stay off and
        // only the app's own origins are allowed. Override with the property
        // musicsync.cors.allowed-origins (env MUSICSYNC_CORS_ALLOWED_ORIGINS).
        registry.addMapping("/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowCredentials(false);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                .addPathPatterns("/api/**")               // protect everything under /api
                .excludePathPatterns(
                        "/api/login/attemptLogin",
                        "/api/users/create",
                        "/api/users/passwordReset/**",
                        "/api/users/passwordReset"
                );
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(currentUserArgumentResolver);
    }
}
