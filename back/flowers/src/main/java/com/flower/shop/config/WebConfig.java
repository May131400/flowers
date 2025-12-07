package com.flower.shop.config;

import com.flower.shop.Interceptor.AdminAuthInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.nio.file.Paths;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private AdminAuthInterceptor adminAuthInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns("/admin/**")
                .excludePathPatterns("/admin/login");
    }
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 添加静态资源处理器
        registry.addResourceHandler("/avatars/**")
                .addResourceLocations(
                        "classpath:/static/avatars/",
                        "file:src/main/resources/static/avatars/",
                        "file:./avatars/"
                );

        registry.addResourceHandler("/images/**")
                .addResourceLocations("classpath:/static/images/");
        // 映射 /uploads/reviews/** 到用户评论上传目录
        registry.addResourceHandler("/uploads/reviews/**")
                .addResourceLocations("file:uploads/reviews/");

        // 添加上传目录的访问
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:uploads/");

        // 🔥 确保这两个映射都存在
        registry.addResourceHandler("/uploads/avatars/**")
                .addResourceLocations("file:uploads/avatars/");

        registry.addResourceHandler("/avatars/**")
                .addResourceLocations("file:uploads/avatars/");
    }

}