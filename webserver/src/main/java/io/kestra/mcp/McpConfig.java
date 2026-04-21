package io.kestra.mcp;

import io.micronaut.context.annotation.ConfigurationProperties;
import lombok.Data;
import lombok.Getter;

import java.time.Duration;
import java.time.temporal.ChronoUnit;

@Data
@ConfigurationProperties("kestra.mcp")
public class McpConfig {
    private ToolCacheConfig toolCacheConfig = new ToolCacheConfig();
    private Duration toolExecutionTimeout = Duration.of(5, ChronoUnit.MINUTES);

    @Getter
    @Data
    public static class ToolCacheConfig {
        private Long maximumSize = 250L;
        private Duration expireAfterAccess = Duration.of(5, ChronoUnit.MINUTES);
    }
}
