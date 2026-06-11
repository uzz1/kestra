<template>
    <SideBar
        v-if="menu"
        :menu
        :showLink="true"
        @menu-collapse="onCollapse"
        :class="{overlay: verticalLayout}"
    >
        <template #footer>
            <ModeToggle />
            <Auth />
        </template>
    </SideBar>
</template>

<script setup lang="ts">
    import {computed} from "vue";
    import SideBar from "../../components/layout/SideBar.vue";
    import Auth from "override/components/auth/Auth.vue";
    import ModeToggle from "./ModeToggle.vue";

    import ChartLineVariant from "vue-material-design-icons/ChartLineVariant.vue";
    import LayersTripleOutline from "vue-material-design-icons/LayersTripleOutline.vue";
    import ServerNetworkOutline from "vue-material-design-icons/ServerNetworkOutline.vue";

    import {useBreakpoints, breakpointsElement} from "@vueuse/core";
    const verticalLayout = useBreakpoints(breakpointsElement).smallerOrEqual("sm");

    const emit = defineEmits<{
        (e: "menu-collapse", folded: boolean): void
    }>();

    function onCollapse(folded: boolean) {
        emit("menu-collapse", folded);
    }

    const menu = computed(() => {
        return [
            {
                title: "Research Lab",
                icon: {element: ChartLineVariant, class: "menu-icon"},
                child: [
                    {
                        title: "Leaderboard",
                        href: {name: "aiats/research-lab/leaderboard"},
                    }
                ]
            },
            {
                title: "Momo",
                icon: {element: LayersTripleOutline, class: "menu-icon"},
                child: [
                    {
                        title: "Queue Monitor",
                        href: {name: "aiats/momo/queue-monitor"},
                    }
                ]
            },
            {
                title: "AI Engine",
                icon: {element: ServerNetworkOutline, class: "menu-icon"},
                child: [
                    {
                        title: "Agent State Inspector",
                        href: {name: "aiats/ai-engine/agent-state"},
                    }
                ]
            }
        ];
    });
</script>
