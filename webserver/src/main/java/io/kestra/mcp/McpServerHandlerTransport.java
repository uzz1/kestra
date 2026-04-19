package io.kestra.mcp;

import io.kestra.core.mcp.repositories.McpRepositoryInterface;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.spec.McpSchema;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Singleton
public class McpServerHandlerTransport {
    private final Map<HandlerKey, KestraFluxStreamableServerTransportProvider> handlers = new ConcurrentHashMap<>();

    @Inject
    McpErrorResponseMapper mcpErrorResponseMapper;

    @Inject
    McpToolService mcpToolService;

    @Inject
    McpRepositoryInterface mcpRepository;

    @Inject
    SessionProxyRepository sessionProxyRepository;

    public KestraFluxStreamableServerTransportProvider getServerHandler(
        KestraMcpTransportContext kestraMcpTransportContext
    ) {
        return handlers.computeIfAbsent(HandlerKey.from(kestraMcpTransportContext), handlerKey -> {
            Map<String, Object> iconMeta = buildIconMeta(handlerKey);
            KestraFluxStreamableServerTransportProvider transportProvider = new KestraFluxStreamableServerTransportProvider(
                mcpErrorResponseMapper,
                sessionProxyRepository,
                iconMeta
            );

            buildServer(handlerKey, transportProvider);
            return transportProvider;
        });
    }

    private Map<String, Object> buildIconMeta(HandlerKey handlerKey) {
        return mcpRepository.findByName(handlerKey.tenantId(), handlerKey.serverId())
            .map(mcp -> {
                String iconUrl = mcp.iconUrl();
                if (iconUrl != null && iconUrl.startsWith("kestra://")) {
                    String tenant = mcp.tenantId() != null ? mcp.tenantId() : "main";
                    iconUrl = "/api/v1/" + tenant + "/mcp/" + mcp.id() + "/icon";
                }
                if (iconUrl == null && mcp.iconTheme() == null) {
                    return null;
                }
                Map<String, Object> meta = new java.util.HashMap<>();
                if (iconUrl != null) {
                    meta.put("iconUrl", iconUrl);
                }
                if (mcp.iconTheme() != null) {
                    meta.put("iconTheme", mcp.iconTheme().name());
                }
                return meta;
            })
            .orElse(null);
    }

    private void buildServer(
        HandlerKey handlerKey,
        KestraFluxStreamableServerTransportProvider serverTransport
    ) {
        McpServer.AsyncSpecification<?> mcpServerSpec = McpServer.async(serverTransport)
            .capabilities(
                McpSchema.ServerCapabilities.builder()
                    .tools(true)
                    .build()
            );

        mcpRepository.findByName(handlerKey.tenantId(), handlerKey.serverId())
            .ifPresent(mcp -> {
                mcpServerSpec.serverInfo(mcp.name(), "1.0.0");
                if (mcp.systemPrompt() != null) {
                    mcpServerSpec.instructions(mcp.systemPrompt());
                }
            });

        mcpServerSpec.tools(this.mcpToolService.listToolSpecsForServer(
            handlerKey.tenantId(),
            handlerKey.namespace(),
            handlerKey.serverId()
        )).build();
    }


    private record HandlerKey(
        String tenantId,
        String namespace,
        String serverId
    ) {
        public static HandlerKey from(KestraMcpTransportContext kestraMcpTransportContext) {
            return new HandlerKey(
                kestraMcpTransportContext.getTenantId(),
                kestraMcpTransportContext.getNamespace(),
                kestraMcpTransportContext.getServerId()
            );
        }
    }
}
