package com.omnidrop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Maps Next.js static export routes (e.g. /discovery -> /discovery.html)
 * when the frontend bundle is served directly from Spring Boot's static resources.
 */
@Configuration
public class StaticUiConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/discovery").setViewName("forward:/discovery.html");
        registry.addViewController("/transfer").setViewName("forward:/transfer.html");
        registry.addViewController("/distribution").setViewName("forward:/distribution.html");
        registry.addViewController("/received").setViewName("forward:/received.html");
        registry.addViewController("/recovery").setViewName("forward:/recovery.html");
        registry.addViewController("/settings").setViewName("forward:/settings.html");
        registry.addViewController("/history").setViewName("forward:/history.html");
    }
}
