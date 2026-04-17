import axios from "axios";
import {defineStore} from "pinia";
import {apiUrl} from "override/utils/route";

export type McpIconTheme = "LIGHT" | "DARK";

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
    iconTheme?: McpIconTheme;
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
    iconTheme?: McpIconTheme;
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

    const uploadIcon = async (id: string, file: File): Promise<McpServer> => {
        const form = new FormData();
        form.append("icon", file);
        const {data} = await axios.post(`${apiUrl()}/mcp/${id}/icon`, form, {withCredentials: true});
        return data;
    };

    const deleteIcon = async (id: string): Promise<void> => {
        await axios.delete(`${apiUrl()}/mcp/${id}/icon`, {withCredentials: true});
    };

    return {list, create, update, remove, toggle, uploadIcon, deleteIcon};
});
