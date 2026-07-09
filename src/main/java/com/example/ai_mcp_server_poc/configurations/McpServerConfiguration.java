package com.example.ai_mcp_server_poc.configurations;

import com.example.ai_mcp_server_poc.services.ScoreService;
import com.example.ai_mcp_server_poc.tools.ScoreTools;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.method.MethodToolCallbackProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class McpServerConfiguration {

    @Bean
    public ToolCallbackProvider scoreToolCallbackProvider(ScoreService scoreService) {
        return MethodToolCallbackProvider.builder()
                .toolObjects(new ScoreTools(scoreService))
                .build();
    }
}
