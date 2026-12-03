package com.upbunify.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Toate controllerele REST stau sub /api/v1; /files, Actuator și Swagger rămân la rădăcină. */
@Configuration
public class ApiPathConfig implements WebMvcConfigurer {

    public static final String API_PREFIX = "/api/v1";

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        // Doar controllerele noastre: și springdoc are un @RestController, iar /v3/api-docs trebuie să rămână la rădăcină.
        configurer.addPathPrefix(API_PREFIX, HandlerTypePredicate.forBasePackage("com.upbunify"));
    }
}
