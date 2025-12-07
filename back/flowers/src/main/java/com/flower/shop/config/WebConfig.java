package com.flower.shop.config;

import com.flower.shop.Interceptor.AdminAuthInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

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
        // 🔥 优化后的配置 - 避免重复和覆盖

        // 1. 映射 /images/** 到静态图片资源
        registry.addResourceHandler("/images/**")
                .addResourceLocations("classpath:/static/images/");

        // 2. 映射 /uploads/reviews/** 到用户评论上传目录
        registry.addResourceHandler("/uploads/reviews/**")
                .addResourceLocations("file:uploads/reviews/");

        // 3. 🔥 关键：/uploads/avatars/** 专门映射到用户上传目录
        registry.addResourceHandler("/uploads/avatars/**")
                .addResourceLocations("file:uploads/avatars/");

        // 4. 🔥 关键：/avatars/** 映射到多个位置，按优先级排序
        registry.addResourceHandler("/avatars/**")
                .addResourceLocations(
                        "classpath:/static/avatars/",           // 优先级1：预置头像（resources下）
                        "file:src/main/resources/static/avatars/", // 优先级2：开发环境
                        "file:uploads/avatars/"                 // 优先级3：用户上传的头像
                );

        // 5. 可选：通用的 /uploads/** 映射（如果需要）
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:uploads/");
    }
}