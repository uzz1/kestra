<template>
    <span class="ee-badge">EE</span>
</template>

<script setup lang="ts">
</script>

<style scoped lang="scss">
    .ee-badge {
        display: inline-flex;
        align-items: center;
        font-size: 0.6875rem;
        font-weight: 700;
        letter-spacing: 0.08em;
        line-height: 1;
        text-transform: uppercase;
        color: oklch(82.8% 0.189 84.429);
        background: oklch(76.9% 0.188 70.08 / 0.15);
        border: 1px solid oklch(76.9% 0.188 70.08 / 0.25);
        border-radius: 3px;
        padding: 2px 5px;
    }
</style>
