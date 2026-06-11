<template>
    <div class="leaderboard-view">
        <h2 class="h5 fw-semibold mb-4">
            Research Lab: Leaderboard
        </h2>
        
        <el-card>
            <el-table :data="researchStore.leaderboard" style="width: 100%" v-loading="researchStore.loadingLeaderboard">
                <el-table-column prop="owner" label="Owner" sortable>
                    <template #default="scope">
                        <el-tag type="info" size="small">
                            {{ scope.row.owner }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="strategy_id" label="Strategy ID" sortable />
                <el-table-column prop="stage" label="Stage" sortable>
                    <template #default="scope">
                        <el-tag :type="getStageType(scope.row.stage)">
                            {{ scope.row.stage }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="composite_score" label="Score" sortable>
                    <template #default="scope">
                        {{ scope.row.composite_score?.toFixed(2) }}
                    </template>
                </el-table-column>
                <el-table-column prop="sharpe_ratio" label="Sharpe" sortable />
                <el-table-column prop="max_drawdown" label="Max Drawdown" sortable />
                <el-table-column prop="win_rate" label="Win Rate" sortable />
                <el-table-column prop="total_trades" label="Total Trades" sortable />
                <el-table-column prop="last_updated" label="Last Updated" sortable>
                    <template #default="scope">
                        {{ scope.row.last_updated ? new Date(scope.row.last_updated).toLocaleString() : '' }}
                    </template>
                </el-table-column>
            </el-table>
        </el-card>
    </div>
</template>

<script setup lang="ts">
    import {onMounted, onUnmounted} from "vue";
    import {useResearchStore} from "../stores/research-store";
    import {streamManager} from "../../../core/stream-manager";

    const researchStore = useResearchStore();

    onMounted(() => {
        streamManager.startPolling("leaderboard", () => researchStore.fetchLeaderboard(), 30000);
    });

    onUnmounted(() => {
        streamManager.stopPolling("leaderboard");
    });

    function getStageType(stage: string): string {
        const map: Record<string, string> = {
            "backtest": "info",
            "shadow": "warning",
            "canary": "primary",
            "production": "success"
        };
        return map[stage] || "info";
    }
</script>

<style scoped>
.leaderboard-view {
    display: flex;
    flex-direction: column;
}
</style>
