package io.kestra.core.mcp.repositories;

import java.util.Optional;

import io.kestra.core.mcp.models.McpServer;
import io.kestra.core.repositories.ArrayListTotal;
import io.micronaut.data.model.Pageable;

public interface McpServerRepositoryInterface {

    Optional<McpServer> get(String tenantId, String id);

    Optional<McpServer> findByName(String tenantId, String name);

    ArrayListTotal<McpServer> list(Pageable pageable, String tenantId);

    McpServer save(McpServer previousMcpServer, McpServer mcpServer);

    Optional<McpServer> delete(String tenantId, String id);
}
