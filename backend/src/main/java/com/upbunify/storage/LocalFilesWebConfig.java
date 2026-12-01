package com.upbunify.storage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/** Servește fișierele salvate de {@link LocalFileStorageService} la /files/**. */
@Configuration
@ConditionalOnProperty(name = "app.storage.provider", havingValue = "local")
public class LocalFilesWebConfig implements WebMvcConfigurer {

    private final String directory;

    public LocalFilesWebConfig(@Value("${app.storage.local.directory}") String directory) {
        this.directory = directory;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String location = Path.of(directory).toAbsolutePath().normalize().toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        registry.addResourceHandler("/files/**").addResourceLocations(location);
    }
}
