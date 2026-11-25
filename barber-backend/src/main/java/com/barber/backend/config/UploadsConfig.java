package com.barber.backend.config;

import com.barber.backend.service.UploadService;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Deixa as imagens enviadas acessíveis em http://servidor/uploads/... */
@Configuration
public class UploadsConfig implements WebMvcConfigurer {

    private final UploadService uploadService;

    public UploadsConfig(UploadService uploadService) {
        this.uploadService = uploadService;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String local = uploadService.getPasta().toUri().toString();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(local.endsWith("/") ? local : local + "/");
    }
}
