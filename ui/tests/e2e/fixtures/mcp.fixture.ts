import {test as base} from "@playwright/test";
import {McpPage} from "../pages/mcp.page";
import {McpApi} from "../api/mcp.api";

interface McpServerInfo {
    id: string;
    name: string;
}

type McpFixtures = {
    mcpApi: McpApi;
    mcpPage: McpPage;
    existingServer: McpServerInfo;
};

export const test = base.extend<McpFixtures>({
    mcpApi: async ({request, baseURL}, use) => {
        const mcpApi = new McpApi(request, baseURL);
        await use(mcpApi);
        await mcpApi.removeMcpServersViaApi();
    },

    mcpPage: async ({page}, use) => {
        const mcpPage = new McpPage(page);
        await use(mcpPage);
    },

    existingServer: async ({request, baseURL, page}, use) => {
        const mcpApi = new McpApi(request, baseURL);
        const server = await mcpApi.createMcpServer(`test-mcp-${Date.now()}`);
        // Navigate to the MCP page AFTER creating the server so the card is
        // visible when the test body starts (fixture initialization is lazy —
        // it runs after beforeEach, so we must navigate here ourselves).
        const mcpPage = new McpPage(page);
        await mcpPage.goto();
        await use(server);
        await mcpApi.removeMcpServersViaApi();
    },
});

export {expect} from "@playwright/test";
