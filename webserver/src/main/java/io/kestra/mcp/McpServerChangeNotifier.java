package io.kestra.mcp;

import io.kestra.core.mcp.models.McpServer;
import io.kestra.core.models.flows.FlowInterface;
import io.kestra.core.models.flows.GenericFlow;
import io.kestra.core.queues.BroadcastQueueInterface;
import io.kestra.core.queues.QueueSubscriber;
import io.kestra.plugin.core.trigger.McpToolTrigger;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.event.ApplicationEventListener;
import io.micronaut.context.event.StartupEvent;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Mono;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import static io.kestra.plugin.core.trigger.McpToolTrigger.DEFAULT_SERVER_ID;

@Slf4j
@Singleton
@Requires(beans = McpServerHandlerTransport.class)
public class McpServerChangeNotifier {
    private final McpServerHandlerTransport mcpServerHandlerTransport;
    private final BroadcastQueueInterface<FlowInterface> flowQueue;
    private final BroadcastQueueInterface<McpServer> mcpQueue;

    private QueueSubscriber<FlowInterface> flowSubscriber;
    private QueueSubscriber<McpServer> mcpSubscriber;

    @Inject
    public McpServerChangeNotifier(
        McpServerHandlerTransport mcpServerHandlerTransport,
        BroadcastQueueInterface<FlowInterface> flowQueue,
        BroadcastQueueInterface<McpServer> mcpQueue
    ) {
        this.mcpServerHandlerTransport = mcpServerHandlerTransport;
        this.flowQueue = flowQueue;
        this.mcpQueue = mcpQueue;
    }

    @PostConstruct
    public void start() {
        this.flowSubscriber = flowQueue.subscriber().subscribe(either -> {
            if (either.isRight()) {
                log.warn("Failed to deserialize flow event for MCP change notification: {}", either.getRight().getMessage());
                return;
            }
            handleFlowChange(either.getLeft());
        });

        this.mcpSubscriber = mcpQueue.subscriber().subscribe(either -> {
            if (either.isRight()) {
                log.warn("Failed to deserialize MCP server event for MCP change notification: {}", either.getRight().getMessage());
                return;
            }
            handleMcpChange(either.getLeft());
        });
    }

    @PreDestroy
    public void stop() {
        if (flowSubscriber != null) {
            flowSubscriber.close();
        }
        if (mcpSubscriber != null) {
            mcpSubscriber.close();
        }
    }

    private void handleFlowChange(FlowInterface flow) {
        Set<String> serverIds = extractMcpServerIds(flow);
        if (serverIds.isEmpty()) {
            return;
        }

        log.debug("Flow id: {} changed; refreshing tools on {} MCP server(s)", flow.getId(), serverIds.size());

        for (String serverId : serverIds) {
            mcpServerHandlerTransport.refreshTools(flow.getTenantId(), serverId, flow.isDisabled() || flow.isDeleted())
                .doOnError(e -> log.error("Failed to refresh tools for server {}: {}", serverId, e.getMessage()))
                .doOnSuccess((_) -> log.debug("Tool list change notification successfully sent serverId: {}", serverId))
                .onErrorComplete()
                .subscribe();
        }
    }

    private void handleMcpChange(McpServer mcpServer) {
        log.debug("MCP server {} changed; evicting cached instance and notifying sessions", mcpServer.id());

        if (!mcpServer.deleted() && mcpServer.enabled()) {
            log.debug("No action needed for server tenantId: {}, serverId: {} as it is not deleted or disabled", mcpServer.tenantId(), mcpServer.id());
            return;
        }

        mcpServerHandlerTransport.evictAndNotify(mcpServer)
            .doOnError(e -> log.error("Failed to evict MCP server {}: {}", mcpServer.id(), e.getMessage()))
            .onErrorComplete()
            .subscribe();
    }

    private Set<String> extractMcpServerIds(FlowInterface flow) {
        if (!(flow instanceof GenericFlow genericFlow)) {
            return Set.of();
        }
        return genericFlow.getTriggers().stream()
            .filter(t -> McpToolTrigger.class.getName().equals(t.getType()))
            .map(t -> (String) t.getAdditionalProperties().getOrDefault("mcpServer", DEFAULT_SERVER_ID))
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());
    }
}
