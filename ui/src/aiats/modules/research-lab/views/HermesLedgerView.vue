<template>
    <div class="hermes-ledger-view">
        <h2 class="h5 fw-semibold mb-4">
            Research Lab: Hermes Ledger
        </h2>
        
        <el-card>
            <el-table :data="researchStore.hermesTasks" style="width: 100%" v-loading="researchStore.loadingHermesTasks">
                <el-table-column prop="task_id" label="Task ID" sortable />
                <el-table-column prop="lane" label="Lane" sortable>
                    <template #default="scope">
                        <el-tag :type="getLaneType(scope.row.lane)">
                            {{ scope.row.lane }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="task_type" label="Type" sortable />
                <el-table-column prop="status" label="Status" sortable>
                    <template #default="scope">
                        <el-tag :type="getStatusType(scope.row.status)">
                            {{ scope.row.status }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="owner" label="Owner" sortable>
                    <template #default="scope">
                        <el-tag type="info" size="small">
                            {{ scope.row.owner }}
                        </el-tag>
                    </template>
                </el-table-column>
                <el-table-column prop="created_at" label="Created At" sortable>
                    <template #default="scope">
                        {{ scope.row.created_at ? new Date(scope.row.created_at).toLocaleString() : '' }}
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
        streamManager.startPolling("hermes-tasks", () => researchStore.fetchHermesTasks(), 30000);
    });

    onUnmounted(() => {
        streamManager.stopPolling("hermes-tasks");
    });

    function getLaneType(lane: string): string {
        const map: Record<string, string> = {
            "signal_atelier": "primary",
            "system_improvement": "success",
            "operations_observer": "warning",
            "kimi_quality_monitor": "danger"
        };
        return map[lane] || "info";
    }

    function getStatusType(status: string): string {
        const map: Record<string, string> = {
            "pending": "warning",
            "running": "primary",
            "completed": "success",
            "failed": "danger"
        };
        return map[status] || "info";
    }
</script>

<style scoped>
.hermes-ledger-view {
    display: flex;
    flex-direction: column;
}
</style>
