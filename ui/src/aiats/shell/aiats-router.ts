import AiatsLayout from "./AiatsLayout.vue";
import AiatsRouteOutlet from "./AiatsRouteOutlet.vue";


export default {
    name: "aiats",
    path: "/:tenant?/aiats",
    component: AiatsRouteOutlet,
    meta: {layout: AiatsLayout},
    redirect: {name: "aiats/research-lab/leaderboard"},
    children: [
        {
            name: "aiats/research-lab/leaderboard",
            path: "research-lab/leaderboard",
            component: () => import("../modules/research-lab/views/LeaderboardView.vue"),
        },
        {
            name: "aiats/research-lab/hermes-ledger",
            path: "research-lab/hermes-ledger",
            component: () => import("../modules/research-lab/views/HermesLedgerView.vue"),
        },
        // Placeholders
        {
            name: "aiats/momo/queue-monitor",
            path: "momo/queue-monitor",
            component: () => import("../modules/momo/views/QueueMonitorView.vue"),
        },
        {
            name: "aiats/ai-engine/agent-state",
            path: "ai-engine/agent-state",
            component: () => import("../modules/ai-engine/views/AgentStateInspectorView.vue"),
        }
    ]
};
