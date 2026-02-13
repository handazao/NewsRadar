package com.newsradar.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EntityScan(basePackages = "com.newsradar.app")
@EnableJpaRepositories(basePackages = "com.newsradar.app")
@EnableScheduling
public class NewsRadarApplication {
    public static void main(String[] args) {
        SpringApplication.run(NewsRadarApplication.class, args);
    }
}
