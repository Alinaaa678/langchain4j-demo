package com.tfzhang.langchain4j.assistant.mcp;

import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.mcp.client.DefaultMcpClient;
import dev.langchain4j.mcp.client.McpClient;
import dev.langchain4j.mcp.client.transport.http.HttpMcpTransport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "app.mcp", name = "enabled", havingValue = "true")
public class McpConfiguration {

    @Bean(destroyMethod = "close")
    public McpClient courseWebSearchMcpClient(@Value("${BIGMODEL_API_KEY:}") String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("启用 MCP 联网搜索前，请先设置 BIGMODEL_API_KEY 环境变量。");
        }
        HttpMcpTransport transport = new HttpMcpTransport.Builder()
                .sseUrl("https://open.bigmodel.cn/api/mcp/web_search/sse?Authorization=" + apiKey)
                .logRequests(true)
                .logResponses(true)
                .build();
        return new DefaultMcpClient.Builder()
                .key("courseWebSearch")
                .transport(transport)
                .build();
    }

    @Bean
    public McpToolProvider mcpToolProvider(McpClient courseWebSearchMcpClient) {
        return McpToolProvider.builder()
                .mcpClients(List.of(courseWebSearchMcpClient))
                .build();
    }
}
