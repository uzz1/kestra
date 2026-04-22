import {test, expect} from "./fixtures/mcp.fixture";

test.describe("MCP Servers admin page", () => {
    test.beforeEach(async ({mcpPage}) => {
        await mcpPage.goto();
    });

    test("loads the page and displays the MCP Servers heading", async ({page}) => {
        await expect(page.getByRole("heading", {name: "MCP Servers"})).toBeVisible();
        await expect(page.getByRole("button", {name: "+ Create Server"})).toBeVisible();
    });

    test("creates a new MCP server via the create modal", async ({mcpPage, mcpApi}) => {
        const serverName = `test-mcp-create-${Date.now()}`;

        await test.step("Open modal and fill form", async () => {
            await mcpPage.openCreateModal();
            await mcpPage.fillServerForm({
                name: serverName,
                description: "A test server",
                serverType: "PRIVATE",
                authType: "BASIC",
            });
        });

        await test.step("Save and verify card appears", async () => {
            await mcpPage.saveServerForm();
            await expect(mcpPage.getCardByName(serverName)).toBeVisible();
        });

        await mcpApi.trackServerByName(serverName);
    });

    test("edits an existing server's description", async ({mcpPage, existingServer}) => {
        await test.step("Open edit modal", async () => {
            await mcpPage.openEditModal(existingServer.name);
        });

        await test.step("Update description and save", async () => {
            await mcpPage.fillServerForm({description: "Updated description"});
            await mcpPage.saveServerForm();
        });

        await test.step("Verify card is still visible after edit", async () => {
            await expect(mcpPage.getCardByName(existingServer.name)).toBeVisible();
        });
    });

    test("toggles a server between enabled and disabled", async ({mcpPage, existingServer}) => {
        await test.step("Verify server starts enabled", async () => {
            expect(await mcpPage.isServerEnabled(existingServer.name)).toBe(true);
        });

        await test.step("Toggle server off", async () => {
            await mcpPage.toggleServer(existingServer.name);
            await expect(mcpPage.getCardByName(existingServer.name)).toHaveClass(/mcp-card--disabled/);
        });

        await test.step("Toggle server back on", async () => {
            await mcpPage.toggleServer(existingServer.name);
            expect(await mcpPage.isServerEnabled(existingServer.name)).toBe(true);
        });
    });

    test("deletes a non-default server", async ({mcpPage, existingServer}) => {
        await test.step("Delete the server", async () => {
            await mcpPage.deleteServer(existingServer.name);
        });

        await test.step("Verify card is no longer visible", async () => {
            await expect(mcpPage.getCardByName(existingServer.name)).not.toBeVisible();
        });
    });

    test("opens connect modal and shows correct SSE URL and client configs", async ({mcpPage, existingServer, page}) => {
        await test.step("Open connect modal", async () => {
            await mcpPage.openConnectModal(existingServer.name);
        });

        await test.step("Verify modal title and SSE URL", async () => {
            await expect(page.getByText(`Connect to ${existingServer.name}`)).toBeVisible();
            // Use <code> to avoid matching the <pre> config blocks that also embed the URL
            await expect(page.locator("code").filter({hasText: existingServer.id})).toBeVisible();
        });

        await test.step("Verify client configuration sections are present", async () => {
            await expect(page.getByText("Claude Desktop")).toBeVisible();
            await expect(page.getByText("Claude Code")).toBeVisible();
            await expect(page.getByText("Cursor", {exact: true})).toBeVisible();
        });
    });
});
