package io.kestra.webserver.controllers.api;

import java.util.List;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import io.kestra.core.junit.annotations.KestraTest;
import io.kestra.core.mcp.models.Mcp;
import io.kestra.core.mcp.services.McpService;
import io.kestra.core.tenant.TenantService;
import io.kestra.core.utils.IdUtils;
import io.kestra.webserver.models.api.ApiMcp;
import io.kestra.webserver.responses.PagedResults;

import io.micronaut.core.type.Argument;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.MediaType;
import io.micronaut.http.client.annotation.Client;
import io.micronaut.http.client.exceptions.HttpClientResponseException;
import io.micronaut.http.client.multipart.MultipartBody;
import io.micronaut.reactor.http.client.ReactorHttpClient;
import jakarta.inject.Inject;

import static io.micronaut.http.HttpRequest.*;
import static org.assertj.core.api.Assertions.assertThat;

@KestraTest
class McpControllerTest {

    private static final String MCP_PATH = "/api/v1/main/mcp";

    @Inject
    @Client("/")
    ReactorHttpClient client;

    @Inject
    McpService mcpService;

    @Test
    void givenValidMcp_whenCreate_thenMcpIsCreated() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());

        // When
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);

        // Then
        assertThat(created).isNotNull();
        assertThat(created.id()).isNotBlank();
        assertThat(created.namespace()).isEqualTo(mcp.namespace());
        assertThat(created.name()).isEqualTo(mcp.name());
        assertThat(created.enabled()).isTrue();
        assertThat(created.created()).isNotNull();
    }

    @Test
    void givenMcpAlreadyExists_whenCreateWithSameName_thenConflictReturned() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());
        client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);

        // When / Then — same name → same derived id → conflict
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.CONFLICT.getCode());
    }

    @Test
    void givenMcpWithMissingRequiredFields_whenCreate_thenValidationErrorReturned() {
        // Given — null name and namespace violate @NotBlank/@NotNull
        ApiMcp mcp = new ApiMcp(null, null, null, null, null, null, null, true, null, null, false, null, null);

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.getCode());
    }

    @Test
    void givenExistingMcp_whenGet_thenMcpIsReturned() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);

        // When
        ApiMcp retrieved = client.toBlocking().retrieve(GET(MCP_PATH + "/" + created.id()), ApiMcp.class);

        // Then
        assertThat(retrieved).isNotNull();
        assertThat(retrieved.id()).isEqualTo(created.id());
        assertThat(retrieved.name()).isEqualTo(mcp.name());
    }

    @Test
    void givenNonExistingMcp_whenGet_thenNotFoundReturned() {
        // Given
        String nonExistentId = IdUtils.create();

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().exchange(GET(MCP_PATH + "/" + nonExistentId), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.NOT_FOUND.getCode());
    }

    @Test
    @SuppressWarnings("unchecked")
    void givenMultipleMcps_whenList_thenPagedResultsReturned() {
        // Given
        ApiMcp mcpOne = buildMcp(IdUtils.create());
        ApiMcp mcpTwo = buildMcp(IdUtils.create());
        ApiMcp createdOne = client.toBlocking().retrieve(POST(MCP_PATH, mcpOne), ApiMcp.class);
        ApiMcp createdTwo = client.toBlocking().retrieve(POST(MCP_PATH, mcpTwo), ApiMcp.class);

        // When
        PagedResults<ApiMcp> results = client.toBlocking().retrieve(
            GET(MCP_PATH + "?page=1&size=100"),
            Argument.of(PagedResults.class, ApiMcp.class)
        );

        // Then
        assertThat(results).isNotNull();
        assertThat(results.getTotal()).isGreaterThanOrEqualTo(2);
        List<String> ids = results.getResults().stream().map(ApiMcp::id).toList();
        assertThat(ids).contains(createdOne.id(), createdTwo.id());
    }

    @Test
    void givenExistingMcp_whenUpdate_thenMcpIsUpdated() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);
        ApiMcp update = new ApiMcp(null, created.namespace(), "Updated Name", created.description(),
            null, null, null, false, null, null, false, null, null);

        // When
        ApiMcp result = client.toBlocking().retrieve(PUT(MCP_PATH + "/" + created.id(), update), ApiMcp.class);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.name()).isEqualTo("Updated Name");
        assertThat(result.enabled()).isFalse();
    }

    @Test
    void givenNonExistingMcp_whenUpdate_thenNotFoundReturned() {
        // Given
        String nonExistentId = IdUtils.create();
        ApiMcp mcp = buildMcp(IdUtils.create());

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().exchange(PUT(MCP_PATH + "/" + nonExistentId, mcp), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.NOT_FOUND.getCode());
    }

    @Test
    void givenExistingMcp_whenDelete_thenNoContentReturned() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);

        // When
        HttpResponse<Void> response = client.toBlocking().exchange(DELETE(MCP_PATH + "/" + created.id()));

        // Then
        assertThat(response.code()).isEqualTo(HttpStatus.NO_CONTENT.getCode());
    }

    @Test
    void givenNonExistingMcp_whenDelete_thenNotFoundReturned() {
        // Given
        String nonExistentId = IdUtils.create();

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().exchange(DELETE(MCP_PATH + "/" + nonExistentId))
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.NOT_FOUND.getCode());
    }

    @Test
    void givenReservedName_whenCreate_thenValidationErrorReturned() {
        // Given — "default" is a reserved name
        ApiMcp mcp = new ApiMcp(null, "io.kestra.test.mcp", Mcp.DEFAULT_NAME,
            "A description", null, null, null, true, null, null, false, null, null);

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.getCode());
    }

    @Test
    void givenExistingMcp_whenUpdateWithReservedName_thenValidationErrorReturned() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);
        ApiMcp renamed = new ApiMcp(null, created.namespace(), Mcp.DEFAULT_NAME,
            created.description(), null, null, null, true, null, null, false, null, null);

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(PUT(MCP_PATH + "/" + created.id(), renamed), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.getCode());
    }

    @Test
    void givenDefaultMcp_whenDelete_thenForbiddenReturned() {
        // Given — provision via the service; the API blocks creating "default" directly
        mcpService.ensureDefaultMcpServer(TenantService.MAIN_TENANT);
        String defaultId = IdUtils.fromParts(Mcp.DEFAULT_NAME, TenantService.MAIN_TENANT);

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().exchange(DELETE(MCP_PATH + "/" + defaultId))
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.FORBIDDEN.getCode());
    }

    @Test
    void givenExistingMcp_whenToggle_thenEnabledStateFlipped() {
        // Given
        ApiMcp mcp = buildMcp(IdUtils.create());
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);
        assertThat(created.enabled()).isTrue();

        // When
        ApiMcp toggled = client.toBlocking().retrieve(
            PATCH(MCP_PATH + "/" + created.id() + "/toggle", ""), ApiMcp.class);

        // Then
        assertThat(toggled.enabled()).isFalse();
    }

    @Test
    void givenNonExistingMcp_whenToggle_thenNotFoundReturned() {
        // Given
        String nonExistentId = IdUtils.create();

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(PATCH(MCP_PATH + "/" + nonExistentId + "/toggle", ""), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.NOT_FOUND.getCode());
    }

    @Test
    void givenValidPng_whenUploadIcon_thenIconIsServed() {
        // Given
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, buildMcp(IdUtils.create())), ApiMcp.class);
        byte[] pngBytes = minimalPngBytes();
        MultipartBody body = MultipartBody.builder()
            .addPart("icon", "icon.png", MediaType.IMAGE_PNG_TYPE, pngBytes)
            .build();

        // When
        ApiMcp withIcon = client.toBlocking().retrieve(
            POST(MCP_PATH + "/" + created.id() + "/icon", body).contentType(MediaType.MULTIPART_FORM_DATA_TYPE),
            ApiMcp.class
        );

        // Then
        assertThat(withIcon.iconUrl()).isNotBlank();
        assertThat(withIcon.iconUrl()).contains("/mcp/" + created.id() + "/icon");

        HttpResponse<byte[]> iconResponse = client.toBlocking().exchange(
            GET(MCP_PATH + "/" + created.id() + "/icon"), byte[].class
        );
        assertThat(iconResponse.code()).isEqualTo(HttpStatus.OK.getCode());
        assertThat(iconResponse.getContentType().map(MediaType::toString).orElse("")).isEqualTo("image/png");
        assertThat(iconResponse.body()).isEqualTo(pngBytes);
    }

    @Test
    void givenOversizedFile_whenUploadIcon_thenUnprocessableEntityReturned() {
        // Given
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, buildMcp(IdUtils.create())), ApiMcp.class);
        byte[] oversized = new byte[501 * 1024]; // 501 KB
        MultipartBody body = MultipartBody.builder()
            .addPart("icon", "icon.png", MediaType.IMAGE_PNG_TYPE, oversized)
            .build();

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(
                POST(MCP_PATH + "/" + created.id() + "/icon", body).contentType(MediaType.MULTIPART_FORM_DATA_TYPE),
                ApiMcp.class
            )
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.getCode());
    }

    @Test
    void givenUnsupportedFormat_whenUploadIcon_thenUnprocessableEntityReturned() {
        // Given
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, buildMcp(IdUtils.create())), ApiMcp.class);
        MultipartBody body = MultipartBody.builder()
            .addPart("icon", "icon.gif", MediaType.of("image/gif"), new byte[]{0x47, 0x49, 0x46})
            .build();

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(
                POST(MCP_PATH + "/" + created.id() + "/icon", body).contentType(MediaType.MULTIPART_FORM_DATA_TYPE),
                ApiMcp.class
            )
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY.getCode());
    }

    @Test
    void givenServerWithIcon_whenDeleteIcon_thenIconRemovedAndGetReturns404() {
        // Given — upload an icon first
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, buildMcp(IdUtils.create())), ApiMcp.class);
        MultipartBody body = MultipartBody.builder()
            .addPart("icon", "icon.png", MediaType.IMAGE_PNG_TYPE, minimalPngBytes())
            .build();
        client.toBlocking().retrieve(
            POST(MCP_PATH + "/" + created.id() + "/icon", body).contentType(MediaType.MULTIPART_FORM_DATA_TYPE),
            ApiMcp.class
        );

        // When
        HttpResponse<Void> deleteResponse = client.toBlocking().exchange(DELETE(MCP_PATH + "/" + created.id() + "/icon"));

        // Then
        assertThat(deleteResponse.code()).isEqualTo(HttpStatus.NO_CONTENT.getCode());

        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().exchange(GET(MCP_PATH + "/" + created.id() + "/icon"), byte[].class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.NOT_FOUND.getCode());
    }

    @Test
    void givenNonExistingServer_whenUploadIcon_thenNotFoundReturned() {
        // Given
        String nonExistentId = IdUtils.create();
        MultipartBody body = MultipartBody.builder()
            .addPart("icon", "icon.png", MediaType.IMAGE_PNG_TYPE, minimalPngBytes())
            .build();

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(
                POST(MCP_PATH + "/" + nonExistentId + "/icon", body).contentType(MediaType.MULTIPART_FORM_DATA_TYPE),
                ApiMcp.class
            )
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.NOT_FOUND.getCode());
    }

    @Test
    void givenEnterpriseAuthType_whenCreate_thenForbiddenReturned() {
        // Given — API_TOKEN requires EE; OSS edition is active in tests
        ApiMcp mcp = new ApiMcp(null, "io.kestra.test.mcp", "test-mcp-" + IdUtils.create(),
            "A description", null, null, Mcp.AuthType.API_TOKEN, true, null, null, false, null, null);

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.FORBIDDEN.getCode());
    }

    @Test
    void givenBasicAuthType_whenCreate_thenMcpIsCreated() {
        // Given — BASIC is the only auth type permitted in OSS
        ApiMcp mcp = new ApiMcp(null, "io.kestra.test.mcp", "test-mcp-" + IdUtils.create(),
            "A description", null, null, Mcp.AuthType.BASIC, true, null, null, false, null, null);

        // When
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);

        // Then
        assertThat(created).isNotNull();
        assertThat(created.authType()).isEqualTo(Mcp.AuthType.BASIC);
    }

    @Test
    void givenEnterpriseAuthType_whenUpdate_thenForbiddenReturned() {
        // Given — create a valid MCP server first, then try to switch to an EE-only auth type
        ApiMcp mcp = buildMcp(IdUtils.create());
        ApiMcp created = client.toBlocking().retrieve(POST(MCP_PATH, mcp), ApiMcp.class);
        ApiMcp update = new ApiMcp(null, created.namespace(), created.name(), created.description(),
            null, null, Mcp.AuthType.API_TOKEN, true, null, null, false, null, null);

        // When / Then
        HttpClientResponseException e = Assertions.assertThrows(
            HttpClientResponseException.class,
            () -> client.toBlocking().exchange(PUT(MCP_PATH + "/" + created.id(), update), ApiMcp.class)
        );
        assertThat(e.getStatus().getCode()).isEqualTo(HttpStatus.FORBIDDEN.getCode());
    }

    /** Returns a minimal 1x1 white PNG (67 bytes) sufficient for upload format/size tests. */
    private static byte[] minimalPngBytes() {
        return new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, // PNG signature
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,         // IHDR chunk length + type
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,         // width=1, height=1
            0x08, 0x02, 0x00, 0x00, 0x00, (byte) 0x90, 0x77, 0x53,  // bit depth, color type, etc.
            (byte) 0xDE, 0x00, 0x00, 0x00, 0x0C, 0x49, 0x44, 0x41, // IDAT chunk
            0x54, 0x08, (byte) 0xD7, 0x63, (byte) 0xF8, (byte) 0xFF,(byte) 0xFF, 0x3F,
            0x00, 0x05, (byte) 0xFE, 0x02, (byte) 0xFE, (byte) 0xDC,(byte) 0xCC, 0x59,
            (byte) 0xE7, 0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, // IEND chunk
            0x44, (byte) 0xAE, 0x42, 0x60, (byte) 0x82
        };
    }

    /** Builds a valid {@link ApiMcp} request payload with a unique name. */
    private static ApiMcp buildMcp(String uniqueSuffix) {
        return new ApiMcp(null, "io.kestra.test.mcp", "test-mcp-" + uniqueSuffix,
            "A test description", null, null, null, true, null, null, false, null, null);
    }
}
