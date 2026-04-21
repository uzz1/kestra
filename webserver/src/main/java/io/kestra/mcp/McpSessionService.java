package io.kestra.mcp;

import io.kestra.core.exceptions.KestraRuntimeException;
import io.kestra.core.mcp.models.McpSession;
import io.kestra.core.queues.BroadcastQueueInterface;
import io.kestra.core.queues.QueueException;
import io.kestra.core.queues.QueueSubscriber;
import io.kestra.core.mcp.repositories.McpSessionRepositoryInterface;
import io.kestra.core.server.ServerInstance;
import io.modelcontextprotocol.spec.McpStreamableServerSession;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Singleton
public class McpSessionService {
    private final McpSessionRepositoryInterface sessionRepository;
    private final BroadcastQueueInterface<McpSession> mcpSessionQueue;
    private final Map<KestraMcpTransportContext, McpStreamableServerSession> streamableSessions = new ConcurrentHashMap<>();
    private QueueSubscriber<McpSession> sessionSubscriber;

    static final Duration SESSION_PURGE_AGE = Duration.ofHours(48);

    @Inject
    public McpSessionService(McpSessionRepositoryInterface sessionRepository, BroadcastQueueInterface<McpSession> mcpSessionQueue) {
        this.sessionRepository = sessionRepository;
        this.mcpSessionQueue = mcpSessionQueue;
    }

    @PostConstruct
    public void startNotificationConsumer() {
        int purged = sessionRepository.purgeOlderThan(Instant.now().minus(SESSION_PURGE_AGE));
        if (purged > 0) {
            log.info("Purged {} orphaned MCP sessions older than {}", purged, SESSION_PURGE_AGE);
        }

        sessionSubscriber = mcpSessionQueue.subscriber().subscribe(either -> {
            if (either.isRight()) {
                log.warn("Failed to deserialize MCP session event: {}", either.getRight().getMessage());
                return;
            }
            McpSession event = either.getLeft();
            if (event.deleted() || !ServerInstance.INSTANCE_ID.equals(event.sseNode())) {
                KestraMcpTransportContext context = KestraMcpTransportContext.builder()
                    .tenantId(event.tenantId())
                    .serverId(event.serverId())
                    .sessionId(event.sessionId())
                    .build();
                Optional.ofNullable(streamableSessions.remove(context))
                    .ifPresent(McpStreamableServerSession::delete);
            }
        });
    }

    @PreDestroy
    public void stopNotificationConsumer() {
        if (sessionSubscriber != null) {
            sessionSubscriber.close();
        }
    }

    public Collection<McpStreamableServerSession> listMcpStreamableServerSession() {
        return streamableSessions.values();
    }

    public void clear() {
        streamableSessions.clear();
    }

    /**
     * Returns true if the session exists in the repository (on any node).
     */
    public boolean sessionExists(KestraMcpTransportContext context) {
        return sessionRepository.find(
            context.getTenantId(), context.getServerId(), context.getSessionId()
        ).isPresent();
    }

    Optional<McpStreamableServerSession> findMcpStreamableServerSession(KestraMcpTransportContext context) {
        return Optional.ofNullable(streamableSessions.get(context));
    }

    /**
     * Registers a newly-initialized session on this node, persisting it to the repository
     * and adding it to the local {@code streamableSessions} map.
     */
    void addProxyForMcpStreamableServerSession(KestraMcpTransportContext context, McpStreamableServerSession mcpStreamableServerSession) {
        if (sessionRepository.find(context.getTenantId(), context.getServerId(), context.getSessionId()).isPresent()) {
            throw new KestraRuntimeException("Unable to add session proxy as one is already registered for session: " + context.getSessionId());
        }
        sessionRepository.save(new McpSession(
            context.getTenantId(), context.getServerId(),
            context.getSessionId(), ServerInstance.INSTANCE_ID, context.getUserId(), false
        ));
        streamableSessions.put(context, mcpStreamableServerSession);
    }

    /**
     * Takes over the SSE ownership of a session that is currently registered on another node.
     * <p>
     * Updates {@code sseNode} in the repository to point to this instance, registers the
     * supplied session locally, and broadcasts the change so the previous owning node can
     * release its in-memory state.
     * <p>
     * Call {@link #deregisterSseSession(KestraMcpTransportContext)} when the SSE connection closes.
     *
     * @param context the transport context identifying the session
     * @param session the local session that will serve the SSE stream
     */
    public void takeSseOwnership(KestraMcpTransportContext context, McpStreamableServerSession session) {
        McpSession updated = new McpSession(
            context.getTenantId(), context.getServerId(),
            context.getSessionId(), ServerInstance.INSTANCE_ID, context.getUserId(), false
        );
        sessionRepository.save(updated);
        streamableSessions.put(context, session);
        try {
            mcpSessionQueue.emit(updated);
        } catch (QueueException e) {
            log.error("Failed to emit session ownership transfer for session {}: {}", context.getSessionId(), e.getMessage(), e);
        }
    }

    /**
     * Removes a session from the local {@code streamableSessions} map when its SSE connection
     * closes. Does not delete the session from the repository — the session remains valid until
     * the client explicitly sends a {@code DELETE} request.
     *
     * @param context the transport context identifying the session
     */
    public void deregisterSseSession(KestraMcpTransportContext context) {
        streamableSessions.remove(context);
    }

    /**
     * Deletes the session from the repository and broadcasts a delete signal so all nodes
     * (including the SSE-owning node) can clean up their local {@code streamableSessions} entry.
     *
     * @param context the transport context identifying the session to close
     */
    public void close(KestraMcpTransportContext context) {
        sessionRepository.find(context.getTenantId(), context.getServerId(), context.getSessionId())
            .ifPresent(session -> {
                sessionRepository.delete(context.getTenantId(), context.getSessionId());
                try {
                    mcpSessionQueue.emit(session.toDeleted());
                } catch (QueueException e) {
                    log.error("Failed to emit session delete signal for session {}: {}", context.getSessionId(), e.getMessage(), e);
                }
            });
    }
}
