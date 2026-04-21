package io.kestra.core.mcp.services;

import io.kestra.core.mcp.models.Mcp;
import io.kestra.core.mcp.repositories.McpRepositoryInterface;
import io.kestra.core.utils.IdUtils;

import jakarta.inject.Inject;
import jakarta.inject.Singleton;

@Singleton
public class McpService {

    private final McpRepositoryInterface mcpRepository;

    @Inject
    public McpService(McpRepositoryInterface mcpRepository) {
        this.mcpRepository = mcpRepository;
    }

    public void ensureDefaultMcpServer(final String tenantId) {
        if (mcpRepository.get(tenantId, Mcp.DEFAULT_NAME).isPresent()) {
            return;
        }

        Mcp defaultServer = new Mcp(
            tenantId,
            Mcp.DEFAULT_NAME,
            Mcp.DEFAULT_NAME,
            "Default MCP server for this tenant. Exposes all MCP Tool triggers as tools.",
            "Expose Kestra flows as tools. Invoke a tool only when the user's request clearly " +
            "maps to executing one of the available flows, using the flow's inputs as the tool " +
            "parameters. Do not invent tools or capabilities beyond the provided flows. If no " +
            "suitable flow exists, state that the request cannot be fulfilled. Do not provide " +
            "explanations about Kestra unless explicitly asked.",
            Mcp.ServerType.PRIVATE,
            Mcp.AuthType.BASIC,
            true,
            false, false, null, null
        );

        mcpRepository.save(null, defaultServer);
    }
}
