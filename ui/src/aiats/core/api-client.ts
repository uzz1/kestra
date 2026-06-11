import axios from "axios";

export const aiatsApiClient = axios.create({
    baseURL: "/api/research",
    headers: {
        "Accept": "application/json",
        "Content-Type": "application/json"
    },
    withCredentials: true
});
