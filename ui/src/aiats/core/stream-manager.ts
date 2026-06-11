import {ref} from "vue";

class StreamManager {
    timers: Map<string, ReturnType<typeof setTimeout> | null>;
    globalMode: ReturnType<typeof ref>;

    constructor() {
        this.timers = new Map();
        this.globalMode = ref("Auto"); // 'Auto', 'Manual', 'Paused'
    }

    startPolling(moduleId: string, callback: () => Promise<void> | void, intervalMs: number = 30000) {
        if (this.timers.has(moduleId)) {
            this.stopPolling(moduleId);
        }
        this.timers.set(moduleId, null); // Initialize so tick() knows it's active
        
        const tick = async () => {
            if (this.globalMode.value === "Auto") {
                try {
                    await callback();
                } catch (e) {
                    console.error(`Polling error for ${moduleId}`, e);
                }
            }
            if (this.timers.has(moduleId)) {
                this.timers.set(moduleId, setTimeout(tick, intervalMs));
            }
        };

        // start immediate fetch
        tick();
    }

    stopPolling(moduleId: string) {
        if (this.timers.has(moduleId)) {
            const timer = this.timers.get(moduleId);
            if (timer) clearTimeout(timer);
            this.timers.delete(moduleId);
        }
    }

    setGlobalMode(mode: string) {
        this.globalMode.value = mode;
    }
}

export const streamManager = new StreamManager();
