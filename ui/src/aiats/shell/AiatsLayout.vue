<template>
    <div class="aiats-layout-wrapper">
        <AiatsSidebar v-if="miscStore.configs && !layoutStore.sideMenuCollapsed" @menu-collapse="onMenuCollapse" />
        <main :class="{'menu-collapsed': layoutStore.sideMenuCollapsed}">
            <TopNavBar :title="topBarTitle" />
            <div class="main-container">
                <router-view />
            </div>
        </main>
    </div>
</template>

<script setup lang="ts">
    import {computed} from "vue";
    import {useRouter} from "vue-router";
    import {useMiscStore} from "override/stores/misc";
    import {useLayoutStore} from "../../stores/layout";
    import AiatsSidebar from "./AiatsSidebar.vue";
    import TopNavBar from "../../components/layout/TopNavBar.vue";
    import {initializeAuthBridge} from "../core/auth-bridge";

    const miscStore = useMiscStore();
    const layoutStore = useLayoutStore();
    const router = useRouter();

    initializeAuthBridge(router);

    function onMenuCollapse(collapsed: boolean) {
        layoutStore.setSideMenuCollapsed(collapsed);
    }

    const topBarTitle = computed(() => {
        return "AIATS Control Center";
    });
</script>

<style scoped lang="scss">
.aiats-layout-wrapper {
    display: flex;
    height: 100vh;
}
main {
    flex-grow: 1;
    display: flex;
    flex-direction: column;
    overflow: hidden;
    min-width: 0;
    transition: margin-left 0.3s ease;
}

.main-container {
    flex-grow: 1;
    overflow-y: auto;
    padding: 1.5rem;
    background: var(--ks-background-body);
}
</style>
