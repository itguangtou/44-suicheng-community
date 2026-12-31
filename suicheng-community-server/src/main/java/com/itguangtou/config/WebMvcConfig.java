package com.itguangtou.config;

import com.itguangtou.interceptor.AuthInterceptor;
import com.itguangtou.interceptor.LogInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;

/**
 * Web MVC 拦截器与本地静态资源配置
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final LogInterceptor logInterceptor;
    private final AuthInterceptor authInterceptor;
    private final FileProperties fileProperties;
    private final org.springframework.beans.factory.ObjectProvider<com.itguangtou.demo.DemoAccess> demo;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        demo.ifAvailable(access -> registry.addInterceptor(access).order(-10));
        registry.addInterceptor(logInterceptor).addPathPatterns("/**")
                .excludePathPatterns("/public/review-check/**");
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(
                        "/",
                        "/auth/wx-login",
                        "/auth/wx-phone-resolve",
                        "/public/review-check/callback", "/public/review-check/{ticket}.jpg",
                        "/public/catalog/products", "/public/care/items",
                        "/public/operations/storefront/{shop}", "/public/review-images/{media}/{index}", "/public/notices",
                        "/auth/admin-login",
                        "/uploads/**",
                        "/error"
                );
    }

    @Override
    public void addFormatters(FormatterRegistry registry) {
        registry.addConverterFactory(new StringToEnumConverterFactory());
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadPath = fileProperties.resolveUploadPath();
        String location = uploadPath.toUri().toString();
        if (!location.endsWith("/")) {
            location = location + "/";
        }
        registry.addResourceHandler("/uploads/**").addResourceLocations(location);
    }
}
