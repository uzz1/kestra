package io.kestra.webserver.filter;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.kestra.core.mcp.models.Mcp;
import io.kestra.core.mcp.repositories.McpRepositoryInterface;
import io.kestra.core.queues.BroadcastQueueInterface;
import io.kestra.core.queues.QueueSubscriber;
import io.kestra.core.tenant.TenantService;
import io.kestra.webserver.services.BasicAuthService;
import io.micronaut.context.annotation.Requires;
import io.micronaut.http.HttpRequest;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MutableHttpResponse;
import io.micronaut.http.annotation.Filter;
import io.micronaut.http.filter.HttpServerFilter;
import io.micronaut.http.filter.ServerFilterChain;
import io.micronaut.http.filter.ServerFilterPhase;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Filter("/api/v1/*/mcp/*/sse")
@Requires(property = "kestra.server-type", pattern = "(WEBSERVER|STANDALONE)")
@Requires(property = "micronaut.security.enabled", notEquals = "true")
public class McpAuthenticationFilter implements HttpServerFilter {

    /** Request attribute set when this filter has already made the auth decision. */
    public static final String MCP_AUTH_HANDLED = "io.kestra.mcp.auth.handled";

    private final McpRepositoryInterface mcpRepository;
    private final BroadcastQueueInterface<Mcp> mcpQueue;
    private final BasicAuthService basicAuthService;
    private final TenantService tenantService;

    private final Cache<McpCacheKey, Mcp> mcpConfigCache = Caffeine.newBuilder()
        .maximumSize(500)
        .expireAfterAccess(5, TimeUnit.MINUTES)
        .build();
    private QueueSubscriber<Mcp> mcpSubscriber;

    @Inject
    public McpAuthenticationFilter(
        McpRepositoryInterface mcpRepository,
        BroadcastQueueInterface<Mcp> mcpQueue,
        BasicAuthService basicAuthService,
        TenantService tenantService
    ) {
        this.mcpRepository = mcpRepository;
        this.mcpQueue = mcpQueue;
        this.basicAuthService = basicAuthService;
        this.tenantService = tenantService;
    }

    @Override
    public int getOrder() {
        return ServerFilterPhase.SECURITY.order() - 1;
    }

    @PostConstruct
    public void startCacheSubscription() {
        mcpSubscriber = mcpQueue.subscriber().subscribe(either -> {
            if (either.isRight()) {
                log.warn("Failed to deserialize MCP server event in auth filter: {}", either.getRight().getMessage());
                return;
            }
            Mcp mcp = either.getLeft();
            McpCacheKey key = new McpCacheKey(mcp.tenantId(), mcp.id());
            if (mcp.deleted()) {
                mcpConfigCache.invalidate(key);
            } else {
                mcpConfigCache.put(key, mcp);
            }
        });
    }

    @PreDestroy
    public void stopCacheSubscription() {
        if (mcpSubscriber != null) {
            mcpSubscriber.close();
        }
    }

    @Override
    public Publisher<MutableHttpResponse<?>> doFilter(HttpRequest<?> request, ServerFilterChain chain) {
        return Mono.fromCallable(() -> resolveServer(request))
            .subscribeOn(Schedulers.boundedElastic())
            .flatMapMany(optMcp -> optMcp.isEmpty()
                ? chain.proceed(request)
                : authenticate(request, chain, optMcp.get()));
    }

    private Optional<Mcp> resolveServer(HttpRequest<?> request) {
        String[] parts = request.getPath().split("/");
        if (parts.length < 7) {
            return Optional.empty();
        }
        String tenantId = tenantService.resolveTenant();
        String serverId = parts[5];
        McpCacheKey key = new McpCacheKey(tenantId, serverId);
        Mcp mcp = mcpConfigCache.getIfPresent(key);
        if (mcp == null) {
            mcp = mcpRepository.get(tenantId, serverId).orElse(null);
            if (mcp != null) {
                mcpConfigCache.put(key, mcp);
            }
        }
        return Optional.ofNullable(mcp);
    }

    private Publisher<MutableHttpResponse<?>> authenticate(
        HttpRequest<?> request,
        ServerFilterChain chain,
        Mcp mcp
    ) {
        if (mcp.serverType() == Mcp.ServerType.PUBLIC) {
            // Public servers require no auth — enabled/disabled is the controller's concern
            request.getAttributes().put(MCP_AUTH_HANDLED, true);
            return chain.proceed(request);
        }

        // PRIVATE server: require Basic auth regardless of enabled state
        if (basicAuthService.isAuthenticated(request)) {
            request.getAttributes().put(MCP_AUTH_HANDLED, true);
            return chain.proceed(request);
        }
        return Flux.just(HttpResponse.<Object>unauthorized().header("WWW-Authenticate", "Basic"));
    }

    private record McpCacheKey(String tenantId, String serverId) {}
}
