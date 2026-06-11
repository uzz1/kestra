<template>
    <div class="aiats-mode-toggle">
        <div class="toggle-container" :class="{'aiats-active': isAiatsMode}">
            <span class="label" @click="toggleMode(false)" :class="{active: !isAiatsMode}">Kestra</span>
            <el-switch
                v-model="isAiatsMode"
                @change="onSwitchChange"
            />
            <span class="label" @click="toggleMode(true)" :class="{active: isAiatsMode}">AIATS</span>
        </div>
    </div>
</template>

<script setup lang="ts">
    import {ref, onMounted, watch} from "vue";
    import {useRouter, useRoute} from "vue-router";

    const isAiatsMode = ref(false);
    const router = useRouter();
    const route = useRoute();

    onMounted(() => {
        isAiatsMode.value = localStorage.getItem("aiats_mode") === "true" || route.path.includes("/aiats");
    });

    watch(() => route.path, (newPath) => {
        isAiatsMode.value = newPath.includes("/aiats");
        localStorage.setItem("aiats_mode", String(isAiatsMode.value));
    });

    function toggleMode(val: boolean) {
        if (isAiatsMode.value === val) return;
        isAiatsMode.value = val;
        onSwitchChange(val);
    }

    function onSwitchChange(val: boolean) {
        localStorage.setItem("aiats_mode", String(val));
        if (val) {
            router.push({name: "aiats/research-lab/leaderboard"});
        } else {
            router.push({name: "home"});
        }
    }
</script>

<style scoped>
.aiats-mode-toggle {
    padding: 15px;
    border-top: 1px solid var(--ks-border-primary);
    display: flex;
    justify-content: center;
}
.toggle-container {
    display: flex;
    align-items: center;
    gap: 8px;
}
.label {
    font-size: 0.8rem;
    cursor: pointer;
    color: var(--ks-content-secondary);
}
.label.active {
    color: var(--ks-content-primary);
    font-weight: 600;
}
</style>
