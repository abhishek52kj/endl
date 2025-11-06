package com.app.endl.user.management.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables Spring's scheduled task processing (@Scheduled).
 * Having this in a separate config avoids modifying your main Application class.
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
    // No beans required; the annotation is sufficient.
}
