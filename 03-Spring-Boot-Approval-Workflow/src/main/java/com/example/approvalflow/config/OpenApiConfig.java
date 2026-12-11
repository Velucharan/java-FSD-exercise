package com.example.approvalflow.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI approvalFlowOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Approval Workflow API")
                        .description("Two-Collection MongoDB Approval Workflow REST API (users & requests)")
                        .version("v1"));
    }
}
