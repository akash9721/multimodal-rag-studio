package com.mmda.MultiModalApplication.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** Registers RagProperties as a Spring bean so any class can receive it through its constructor. */
@Configuration
@EnableConfigurationProperties(RagProperties.class)
public class AppConfig {
}
