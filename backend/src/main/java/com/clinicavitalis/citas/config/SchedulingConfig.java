package com.clinicavitalis.citas.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Activa las tareas programadas con {@code @Scheduled} (envío de avisos y expiración de reservas). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
