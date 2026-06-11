import {defineStore} from "pinia";
import {aiatsApiClient} from "../../../core/api-client";

export const useResearchStore = defineStore("aiatsResearch", {
    state: () => ({
        leaderboard: [],
        loadingLeaderboard: false,
        errorLeaderboard: null as any,
        hermesTasks: [],
        loadingHermesTasks: false,
        errorHermesTasks: null as any,
    }),
    actions: {
        async fetchLeaderboard() {
            this.loadingLeaderboard = true;
            this.errorLeaderboard = null;
            try {
                const response = await aiatsApiClient.get("/leaderboard");
                this.leaderboard = response.data.data || [];
            } catch (err) {
                this.errorLeaderboard = err;
            } finally {
                this.loadingLeaderboard = false;
            }
        },
        async fetchHermesTasks() {
            this.loadingHermesTasks = true;
            this.errorHermesTasks = null;
            try {
                const response = await aiatsApiClient.get("/hermes/tasks");
                this.hermesTasks = response.data.data || [];
            } catch (err) {
                this.errorHermesTasks = err;
            } finally {
                this.loadingHermesTasks = false;
            }
        }
    }
});
