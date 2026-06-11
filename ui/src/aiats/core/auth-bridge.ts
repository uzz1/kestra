import {aiatsApiClient} from "./api-client";
import type {Router} from "vue-router";

let initialized = false;

export function initializeAuthBridge(router: Router) {
    if (initialized) return;
    initialized = true;

    aiatsApiClient.interceptors.response.use(response => {
        return response;
    }, error => {
        if (error.response && error.response.status === 401) {
            router.push({
                name: "login",
                params: router.currentRoute.value.params
            });
        }
        return Promise.reject(error);
    });
}
