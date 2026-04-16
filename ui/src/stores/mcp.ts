import axios from "axios";
import {defineStore} from "pinia";
import {apiUrl} from "override/utils/route";

export interface McpServer {
    id: string;
    name: string;
    namespace: string;
    description?: string;
    systemPrompt?: string;
    serverType: "PRIVATE" | "PUBLIC";
    authType: "BASIC" | "API_TOKEN" | "OAUTH2";
    enabled: boolean;
    iconUrl?: string;
    isDefault: boolean;
}

export interface McpServerPayload {
    name: string;
    namespace: string;
    description?: string;
    systemPrompt?: string;
    serverType: "PRIVATE" | "PUBLIC";
    authType: "BASIC" | "API_TOKEN" | "OAUTH2";
    enabled: boolean;
    iconUrl?: string;
}

export const useMcpStore = defineStore("mcp", () => {
    const list = async (): Promise<{results: McpServer[], total: number}> => {
        const {data} = await axios.get(`${apiUrl()}/mcp`, {withCredentials: true});
        return data;
    };

    const create = async (payload: McpServerPayload): Promise<McpServer> => {
        const {data} = await axios.post(`${apiUrl()}/mcp`, payload, {withCredentials: true});
        return data;
    };

    const update = async (id: string, payload: McpServerPayload): Promise<McpServer> => {
        const {data} = await axios.put(`${apiUrl()}/mcp/${id}`, payload, {withCredentials: true});
        return data;
    };

    const remove = async (id: string): Promise<void> => {
        await axios.delete(`${apiUrl()}/mcp/${id}`, {withCredentials: true});
    };

    const toggle = async (id: string): Promise<McpServer> => {
        const {data} = await axios.patch(`${apiUrl()}/mcp/${id}/toggle`, undefined, {withCredentials: true});
        return data;
    };

    return {list, create, update, remove, toggle};
});
