package com.app.endl.user.management.config;

import com.app.endl.user.management.util.RequestLoggingFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class FilterRegistration {

    // FIX: Renaming the bean method to avoid conflict with FilterConfiguration.class
    @Bean
    public FilterRegistrationBean<RequestLoggingFilter> auditFilterRegistration(RequestLoggingFilter filter) {
        FilterRegistrationBean<RequestLoggingFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setOrder(Integer.MIN_VALUE); 
        registration.addUrlPatterns("/api/*"); 
        return registration;
    }
}