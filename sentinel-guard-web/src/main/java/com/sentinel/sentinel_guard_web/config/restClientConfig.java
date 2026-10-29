package com.sentinel.sentinel_guard_web.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class restClientConfig {
    @Bean
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder()
                .baseUrl("http://localhost:8080");
    }

    @Bean
    public RestClient restClient(RestClient.Builder builder) {
        return builder.build();
    }
}
