import {APIRequestContext} from "playwright/test";
import {BaseApi} from "./base.api";

interface McpServerResponse {
    id: string;
    name: string;
    serverType: string;
    authType: string;
    enabled: boolean;
    isDefault: boolean;
}

export class McpApi extends BaseApi {
    private readonly serverIds: string[] = [];

    constructor(public readonly requests: APIRequestContext, protected readonly baseURL: string | undefined) {
        super(requests, baseURL);
    }

    async createMcpServer(name: string, serverType = "PRIVATE", authType = "BASIC"): Promise<McpServerResponse> {
        const response = await this.request.post(`${this.apiUrl}/mcp`, {
            headers: {
                "Content-Type": "application/json",
                "Authorization": McpApi.AUTH,
            },
            data: JSON.stringify({name, serverType, authType, enabled: true}),
        });

        const status = response.status();
        if (status !== 200) {
            throw new Error(`MCP server creation failed with HTTP ${status}`);
        }

        const body: McpServerResponse = await response.json();
        this.serverIds.push(body.id);
        return body;
    }

    async trackServerByName(name: string): Promise<void> {
        const response = await this.request.get(`${this.apiUrl}/mcp`, {
            headers: {"Authorization": McpApi.AUTH},
        });
        const data = await response.json();
        const server = data.results?.find((s: {name: string; id: string}) => s.name === name);
        if (server) {
            this.serverIds.push(server.id);
        }
    }

    async removeMcpServersViaApi(): Promise<void> {
        for (const id of this.serverIds) {
            const status = (await this.request.delete(`${this.apiUrl}/mcp/${id}`, {
                headers: {"Authorization": McpApi.AUTH},
            })).status();

            if (status !== 204 && status !== 404) {
                throw new Error(`Deletion of MCP server ${id} failed with HTTP ${status}`);
            }
        }
    }
}
