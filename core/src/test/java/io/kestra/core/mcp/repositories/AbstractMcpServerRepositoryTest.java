package io.kestra.core.mcp.repositories;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;

import io.kestra.core.mcp.models.McpServer;
import io.kestra.core.mcp.repositories.McpServerRepositoryInterface;
import io.kestra.core.mcp.services.McpServerService;
import io.kestra.core.utils.IdUtils;
import io.kestra.core.utils.TestsUtils;

import io.micronaut.data.model.Pageable;
import io.micronaut.test.extensions.junit5.annotation.MicronautTest;
import jakarta.inject.Inject;

import io.kestra.core.repositories.ArrayListTotal;

import static org.assertj.core.api.Assertions.assertThat;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@MicronautTest(transactional = false)
public abstract class AbstractMcpServerRepositoryTest {

    @Inject
    private McpServerRepositoryInterface mcpServerRepository;

    @Inject
    private McpServerService mcpServerService;

    @Test
    void givenNewMcpWhenSaveThenPersistedWithTimestamps() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer mcpServer = createMcpServer(tenant);

        // When
        McpServer saved = mcpServerRepository.save(null, mcpServer);

        // Then
        assertThat(saved.id()).isEqualTo(mcpServer.id());
        assertThat(saved.name()).isEqualTo(mcpServer.name());
        assertThat(saved.enabled()).isTrue();
        assertThat(saved.deleted()).isFalse();
        assertThat(saved.created()).isNotNull();
        assertThat(saved.updated()).isNotNull();
    }

    @Test
    void givenExistingMcpWhenGetThenReturned() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer saved = mcpServerRepository.save(null, createMcpServer(tenant));

        // When
        Optional<McpServer> found = mcpServerRepository.get(tenant, saved.id());

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().id()).isEqualTo(saved.id());
        assertThat(found.get().name()).isEqualTo(saved.name());
    }

    @Test
    void givenUnknownIdWhenGetThenEmpty() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());

        // When
        Optional<McpServer> found = mcpServerRepository.get(tenant, "non-existent-id");

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void givenExistingMcpWhenUpdateThenChangesPersistedAndCreatedPreserved() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer original = mcpServerRepository.save(null, createMcpServer(tenant));
        McpServer updated = new McpServer(tenant, original.id(),
            "Updated Name", "Updated description", null, null, null, false, false, false, null, null);

        // When
        McpServer result = mcpServerRepository.save(original, updated);

        // Then
        assertThat(result.name()).isEqualTo("Updated Name");
        assertThat(result.description()).isEqualTo("Updated description");
        assertThat(result.enabled()).isFalse();
        assertThat(result.created()).isEqualTo(original.created());
        assertThat(result.updated()).isAfterOrEqualTo(original.updated());
    }

    @Test
    void givenUnchangedMcpWhenSaveThenPreviousReturned() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer original = mcpServerRepository.save(null, createMcpServer(tenant));

        // When
        McpServer result = mcpServerRepository.save(original, original);

        // Then
        assertThat(result).isEqualTo(original);
    }

    @Test
    void givenExistingMcpWhenDeleteThenSoftDeletedAndNoLongerVisible() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer saved = mcpServerRepository.save(null, createMcpServer(tenant));

        // When
        Optional<McpServer> deleted = mcpServerRepository.delete(tenant, saved.id());

        // Then
        assertThat(deleted).isPresent();
        assertThat(deleted.get().deleted()).isTrue();
        assertThat(mcpServerRepository.get(tenant, saved.id())).isEmpty();
    }

    @Test
    void givenUnknownIdWhenDeleteThenEmpty() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());

        // When
        Optional<McpServer> result = mcpServerRepository.delete(tenant, "non-existent-id");

        // Then
        assertThat(result).isEmpty();
    }

    @Test
    void givenMultipleMcpsWhenListThenAllReturned() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        mcpServerRepository.save(null, createMcpServer(tenant));
        mcpServerRepository.save(null, createMcpServer(tenant));

        // When
        ArrayListTotal<McpServer> results = mcpServerRepository.list(Pageable.from(1, 10), tenant);

        // Then
        assertThat(results.size()).isEqualTo(2);
        assertThat(results.getTotal()).isEqualTo(2);
    }

    @Test
    void givenDeletedMcpWhenListThenExcludedFromResults() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer toDelete = mcpServerRepository.save(null, createMcpServer(tenant));
        mcpServerRepository.save(null, createMcpServer(tenant));
        mcpServerRepository.delete(tenant, toDelete.id());

        // When
        ArrayListTotal<McpServer> results = mcpServerRepository.list(Pageable.from(1, 10), tenant);

        // Then
        assertThat(results.size()).isEqualTo(1);
    }

    @Test
    void givenMcpsAcrossTenantsWhenListThenOnlyCurrentTenantReturned() {
        // Given
        String tenant1 = TestsUtils.randomTenant(this.getClass().getSimpleName());
        String tenant2 = TestsUtils.randomTenant(this.getClass().getSimpleName());
        mcpServerRepository.save(null, createMcpServer(tenant1));
        mcpServerRepository.save(null, createMcpServer(tenant2));

        // When / Then
        assertThat(mcpServerRepository.list(Pageable.from(1, 10), tenant1).size()).isEqualTo(1);
        assertThat(mcpServerRepository.list(Pageable.from(1, 10), tenant2).size()).isEqualTo(1);
    }

    @Test
    void givenExistingMcpWhenFindByNameThenReturned() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer saved = mcpServerRepository.save(null, createMcpServer(tenant));

        // When
        Optional<McpServer> found = mcpServerRepository.findByName(tenant, saved.name());

        // Then
        assertThat(found).isPresent();
        assertThat(found.get().id()).isEqualTo(saved.id());
        assertThat(found.get().name()).isEqualTo(saved.name());
    }

    @Test
    void givenUnknownNameWhenFindByNameThenEmpty() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());

        // When
        Optional<McpServer> found = mcpServerRepository.findByName(tenant, "non-existent-name");

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void givenMcpFromOtherTenantWhenFindByNameThenEmpty() {
        // Given
        String tenant1 = TestsUtils.randomTenant(this.getClass().getSimpleName());
        String tenant2 = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer saved = mcpServerRepository.save(null, createMcpServer(tenant1));

        // When
        Optional<McpServer> found = mcpServerRepository.findByName(tenant2, saved.name());

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void givenDeletedMcpWhenFindByNameThenEmpty() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        McpServer saved = mcpServerRepository.save(null, createMcpServer(tenant));
        mcpServerRepository.delete(tenant, saved.id());

        // When
        Optional<McpServer> found = mcpServerRepository.findByName(tenant, saved.name());

        // Then
        assertThat(found).isEmpty();
    }

    @Test
    void givenNoDefaultServer_whenEnsureDefault_thenDefaultServerCreated() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());

        // When
        mcpServerService.ensureDefaultMcpServer(tenant);

        // Then
        String defaultId = IdUtils.fromParts(McpServer.DEFAULT_NAME, tenant);
        Optional<McpServer> found = mcpServerRepository.get(tenant, defaultId);
        assertThat(found).isPresent();
        assertThat(found.get().name()).isEqualTo(McpServer.DEFAULT_NAME);
        assertThat(found.get().isDefault()).isTrue();
        assertThat(found.get().enabled()).isTrue();
        assertThat(found.get().created()).isNotNull();
    }

    @Test
    void givenExistingDefaultServer_whenEnsureDefault_thenIdempotent() {
        // Given
        String tenant = TestsUtils.randomTenant(this.getClass().getSimpleName());
        mcpServerService.ensureDefaultMcpServer(tenant);

        // When — call again
        mcpServerService.ensureDefaultMcpServer(tenant);

        // Then — exactly one default server, no duplicate
        ArrayListTotal<McpServer> results = mcpServerRepository.list(Pageable.from(1, 100), tenant);
        long defaultCount = results.stream().filter(McpServer::isDefault).count();
        assertThat(defaultCount).isEqualTo(1);
    }

    private static McpServer createMcpServer(String tenantId) {
        String id = IdUtils.create();
        return new McpServer(tenantId, id, "io.kestra.test", "Test MCP " + id, "A test MCP server", null, null, true, false, false, null, null);
    }
}
