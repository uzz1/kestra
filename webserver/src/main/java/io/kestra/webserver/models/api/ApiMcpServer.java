package io.kestra.webserver.models.api;

import io.kestra.core.mcp.models.McpServer;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/**
 * API DTO for MCP server creation, update, and retrieval.
 * <p>
 * Decouples the public API contract from the internal {@link McpServer} domain object.
 * Read-only fields ({@code id}, {@code isDefault}, {@code created}, {@code updated}) are
 * populated in responses and ignored in request bodies.
 */
public record ApiMcpServer(
    @Schema(description = "Unique identifier of the MCP server, derived from its name.", accessMode = Schema.AccessMode.READ_ONLY)
    String id,

    @Schema(description = "Unique name of the MCP server.")
    @NotNull @NotBlank
    String name,

    @Schema(description = "Human-readable description of the MCP server.")
    String description,

    @Schema(description = "System prompt sent to the AI model when using this server.")
    String systemPrompt,

    @Schema(description = "Visibility of the server.")
    McpServer.ServerType serverType,

    @Schema(description = "Authentication type for private servers.")
    McpServer.AuthType authType,

    @Schema(description = "Whether the MCP server is enabled.")
    boolean enabled,

    @Schema(description = "Whether this is the default MCP server, auto-provisioned per tenant.", accessMode = Schema.AccessMode.READ_ONLY)
    boolean isDefault,

    @Schema(description = "Timestamp when the server was created.", accessMode = Schema.AccessMode.READ_ONLY)
    Instant created,

    @Schema(description = "Timestamp when the server was last updated.", accessMode = Schema.AccessMode.READ_ONLY)
    Instant updated
) {
    /**
     * Creates an {@link ApiMcpServer} response DTO from a domain {@link McpServer}.
     *
     * @param mcpServer the domain object
     * @return the corresponding API DTO
     */
    public static ApiMcpServer from(final McpServer mcpServer) {
        return new ApiMcpServer(
            mcpServer.id(),
            mcpServer.name(),
            mcpServer.description(),
            mcpServer.systemPrompt(),
            mcpServer.serverType(),
            mcpServer.authType(),
            mcpServer.enabled(),
            mcpServer.isDefault(),
            mcpServer.created(),
            mcpServer.updated()
        );
    }
}
