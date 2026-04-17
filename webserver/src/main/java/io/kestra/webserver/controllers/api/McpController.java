package io.kestra.webserver.controllers.api;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import io.kestra.core.exceptions.ConflictException;
import io.kestra.core.exceptions.InvalidException;
import io.kestra.core.mcp.models.Mcp;
import io.kestra.core.mcp.repositories.McpRepositoryInterface;
import io.kestra.core.storages.StorageInterface;
import io.kestra.core.tenant.TenantService;
import io.kestra.core.utils.EditionProvider;
import io.kestra.core.utils.IdUtils;
import io.kestra.webserver.models.api.ApiMcp;
import io.kestra.webserver.responses.PagedResults;
import io.kestra.webserver.utils.PageableUtils;

import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.*;
import io.micronaut.http.exceptions.HttpStatusException;
import io.micronaut.http.multipart.CompletedFileUpload;
import io.micronaut.http.server.types.files.StreamedFile;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import lombok.extern.slf4j.Slf4j;

@Controller("/api/v1/{tenant}/mcp")
@Slf4j
public class McpController {

    private static final long MAX_ICON_SIZE_BYTES = 500L * 1024;

    private static final Set<String> ALLOWED_ICON_CONTENT_TYPES = Set.of(
        "image/png", "image/jpeg", "image/webp", "image/svg+xml"
    );

    private static final Map<String, String> CONTENT_TYPE_TO_EXTENSION = Map.of(
        "image/png", "png",
        "image/jpeg", "jpg",
        "image/webp", "webp",
        "image/svg+xml", "svg"
    );

    private static final Map<String, String> EXTENSION_TO_CONTENT_TYPE = Map.of(
        "png", "image/png",
        "jpg", "image/jpeg",
        "webp", "image/webp",
        "svg", "image/svg+xml"
    );

    @Inject
    private McpRepositoryInterface mcpRepository;

    @Inject
    protected TenantService tenantService;

    @Inject
    private EditionProvider editionProvider;

    @Inject
    private StorageInterface storageInterface;

    @ExecuteOn(TaskExecutors.IO)
    @Get
    @Operation(tags = {"Mcp"}, summary = "List MCP servers")
    public PagedResults<ApiMcp> listMcps(
        @Parameter(description = "The current page") @QueryValue(defaultValue = "1") @Min(1) int page,
        @Parameter(description = "The current page size") @QueryValue(defaultValue = "10") @Min(1) int size,
        @Parameter(description = "The sort of current page") @Nullable @QueryValue List<String> sort) {
        return PagedResults.of(
            mcpRepository.list(PageableUtils.from(page, size, sort), tenantService.resolveTenant())
                .map(ApiMcp::from)
        );
    }

    @ExecuteOn(TaskExecutors.IO)
    @Get(uri = "{id}")
    @Operation(tags = {"Mcp"}, summary = "Get an MCP server")
    public ApiMcp getMcp(
        @Parameter(description = "The MCP server id") @PathVariable String id) {
        return mcpRepository.get(tenantService.resolveTenant(), id)
            .map(ApiMcp::from)
            .orElse(null);
    }

    @ExecuteOn(TaskExecutors.IO)
    @Post
    @Operation(tags = {"Mcp"}, summary = "Create an MCP server")
    public HttpResponse<ApiMcp> createMcp(
        @RequestBody(description = "The MCP server to create") @Body @Valid ApiMcp mcp) {
        String tenantId = tenantService.resolveTenant();

        if (Mcp.DEFAULT_NAME.equals(mcp.name())) {
            throw new InvalidException(mcp, "MCP name '" + Mcp.DEFAULT_NAME + "' is reserved");
        }

        requireEnvCompatibleAuthType(mcp.authType());

        String id = IdUtils.from(mcp.name());
        if (mcpRepository.get(tenantId, id).isPresent()) {
            throw new ConflictException("MCP server already exists for id: '" + id + "'");
        }

        Mcp toSave = new Mcp(tenantId, null, mcp.namespace(),
            mcp.name(), mcp.description(), mcp.systemPrompt(), mcp.serverType(), mcp.authType(),
            mcp.enabled(), null, mcp.iconTheme(), false, false, null, null);

        return HttpResponse.ok(ApiMcp.from(mcpRepository.save(null, toSave)));
    }

    @ExecuteOn(TaskExecutors.IO)
    @Put(uri = "{id}")
    @Operation(tags = {"Mcp"}, summary = "Update an MCP server")
    public HttpResponse<ApiMcp> updateMcp(
        @Parameter(description = "The MCP server id") @PathVariable String id,
        @RequestBody(description = "The MCP server to update") @Body @Valid ApiMcp mcp) {
        String tenantId = tenantService.resolveTenant();

        Optional<Mcp> existing = mcpRepository.get(tenantId, id);
        if (existing.isEmpty()) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "MCP server not found: " + id);
        }

        if (Mcp.DEFAULT_NAME.equals(mcp.name()) != existing.get().isDefault()) {
            throw new InvalidException(mcp, "MCP name '" + Mcp.DEFAULT_NAME + "' is reserved");
        }

        requireEnvCompatibleAuthType(mcp.authType());

        // iconUrl is managed exclusively via the dedicated icon endpoints — preserve existing value
        Mcp toSave = new Mcp(tenantId, id, mcp.namespace(),
            mcp.name(), mcp.description(), mcp.systemPrompt(), mcp.serverType(), mcp.authType(),
            mcp.enabled(), existing.get().iconUrl(), mcp.iconTheme(), false, false, null, null);

        return HttpResponse.ok(ApiMcp.from(mcpRepository.save(existing.get(), toSave)));
    }

    @ExecuteOn(TaskExecutors.IO)
    @Delete(uri = "{id}")
    @Operation(tags = {"Mcp"}, summary = "Delete an MCP server")
    public HttpResponse<Void> deleteMcp(
        @Parameter(description = "The MCP server id") @PathVariable String id) {
        String tenantId = tenantService.resolveTenant();
        Optional<Mcp> existing = mcpRepository.get(tenantId, id);
        if (existing.isEmpty()) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "MCP server not found: " + id);
        }
        if (existing.get().isDefault()) {
            throw new HttpStatusException(HttpStatus.FORBIDDEN, "The default MCP server cannot be deleted");
        }
        return mcpRepository.delete(tenantId, id)
            .map(ignored -> HttpResponse.<Void>status(HttpStatus.NO_CONTENT))
            .orElse(HttpResponse.status(HttpStatus.NOT_FOUND));
    }

    @ExecuteOn(TaskExecutors.IO)
    @Post(uri = "{id}/icon", consumes = MediaType.MULTIPART_FORM_DATA)
    @Operation(tags = {"Mcp"}, summary = "Upload an icon for an MCP server")
    public HttpResponse<ApiMcp> uploadMcpIcon(
        @Parameter(description = "The MCP server id") @PathVariable String id,
        @Parameter(description = "The icon file (PNG, JPEG, WebP, or SVG; max 500 KB)") @Part CompletedFileUpload icon) throws IOException {
        String tenantId = tenantService.resolveTenant();
        Mcp existing = mcpRepository.get(tenantId, id)
            .orElseThrow(() -> new HttpStatusException(HttpStatus.NOT_FOUND, "MCP server not found: " + id));

        String contentType = icon.getContentType().map(MediaType::toString).orElse("");
        if (!ALLOWED_ICON_CONTENT_TYPES.contains(contentType)) {
            throw new HttpStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Unsupported icon format. Allowed: PNG, JPEG, WebP, SVG");
        }
        if (icon.getSize() > MAX_ICON_SIZE_BYTES) {
            throw new HttpStatusException(HttpStatus.UNPROCESSABLE_ENTITY,
                "Icon file exceeds the 500 KB size limit");
        }

        String ext = CONTENT_TYPE_TO_EXTENSION.get(contentType);
        URI iconUri = URI.create("/mcp/" + id + "/icon." + ext);

        if (existing.iconUrl() != null && existing.iconUrl().startsWith("kestra://")) {
            storageInterface.delete(tenantId, null, URI.create(existing.iconUrl()));
        }

        URI stored = storageInterface.put(tenantId, null, iconUri, icon.getInputStream());
        Mcp updated = new Mcp(tenantId, id, existing.namespace(),
            existing.name(), existing.description(), existing.systemPrompt(),
            existing.serverType(), existing.authType(), existing.enabled(),
            stored.toString(), existing.iconTheme(), false, false, null, null);

        return HttpResponse.ok(ApiMcp.from(mcpRepository.save(existing, updated)));
    }

    @ExecuteOn(TaskExecutors.IO)
    @Get(uri = "{id}/icon", produces = MediaType.APPLICATION_OCTET_STREAM)
    @Operation(tags = {"Mcp"}, summary = "Get the icon for an MCP server")
    public HttpResponse<StreamedFile> getMcpIcon(
        @Parameter(description = "The MCP server id") @PathVariable String id) throws IOException {
        String tenantId = tenantService.resolveTenant();
        Mcp mcp = mcpRepository.get(tenantId, id)
            .orElseThrow(() -> new HttpStatusException(HttpStatus.NOT_FOUND, "MCP server not found: " + id));

        if (mcp.iconUrl() == null || !mcp.iconUrl().startsWith("kestra://")) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "No icon set for MCP server: " + id);
        }

        URI iconUri = URI.create(mcp.iconUrl());
        String path = iconUri.getPath();
        String ext = path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : "";
        String contentType = EXTENSION_TO_CONTENT_TYPE.getOrDefault(ext, MediaType.APPLICATION_OCTET_STREAM);

        InputStream stream = storageInterface.get(tenantId, null, iconUri);
        return HttpResponse.ok(new StreamedFile(stream, MediaType.of(contentType)));
    }

    @ExecuteOn(TaskExecutors.IO)
    @Delete(uri = "{id}/icon")
    @Operation(tags = {"Mcp"}, summary = "Delete the icon for an MCP server")
    public HttpResponse<Void> deleteMcpIcon(
        @Parameter(description = "The MCP server id") @PathVariable String id) throws IOException {
        String tenantId = tenantService.resolveTenant();
        Mcp existing = mcpRepository.get(tenantId, id)
            .orElseThrow(() -> new HttpStatusException(HttpStatus.NOT_FOUND, "MCP server not found: " + id));

        if (existing.iconUrl() != null && existing.iconUrl().startsWith("kestra://")) {
            storageInterface.delete(tenantId, null, URI.create(existing.iconUrl()));
        }

        Mcp updated = new Mcp(tenantId, id, existing.namespace(),
            existing.name(), existing.description(), existing.systemPrompt(),
            existing.serverType(), existing.authType(), existing.enabled(),
            null, existing.iconTheme(), false, false, null, null);
        mcpRepository.save(existing, updated);

        return HttpResponse.status(HttpStatus.NO_CONTENT);
    }

    private void requireEnvCompatibleAuthType(Mcp.AuthType authType) {
        if (editionProvider.get() == EditionProvider.Edition.OSS && authType != null && authType != Mcp.AuthType.BASIC) {
            throw new HttpStatusException(HttpStatus.FORBIDDEN, "Auth type '" + authType + "' requires Enterprise Edition");
        }
    }

    @ExecuteOn(TaskExecutors.IO)
    @Patch(uri = "{id}/toggle")
    @Operation(tags = {"Mcp"}, summary = "Toggle an MCP server's enabled state")
    public HttpResponse<ApiMcp> toggleMcp(
        @Parameter(description = "The MCP server id") @PathVariable String id) {
        String tenantId = tenantService.resolveTenant();
        Optional<Mcp> existing = mcpRepository.get(tenantId, id);
        if (existing.isEmpty()) {
            throw new HttpStatusException(HttpStatus.NOT_FOUND, "MCP server not found: " + id);
        }
        Mcp mcp = existing.get();
        Mcp toggled = new Mcp(tenantId, mcp.id(), mcp.namespace(),
            mcp.name(), mcp.description(), mcp.systemPrompt(), mcp.serverType(), mcp.authType(),
            !mcp.enabled(), mcp.iconUrl(), mcp.iconTheme(), false, false, null, null);
        return HttpResponse.ok(ApiMcp.from(mcpRepository.save(mcp, toggled)));
    }
}
