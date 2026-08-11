package com.astra.core.core.event;

import com.astra.core.AstraCorePlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class EventBus {

    private final AstraCorePlugin plugin;
    private final Map<Class<? extends AstraEvent>, List<AstraListener>> listeners = new ConcurrentHashMap<Class<? extends AstraEvent>, List<AstraListener>>();

    public EventBus(AstraCorePlugin plugin) {
        this.plugin = plugin;
    }

    public void register(Class<? extends AstraEvent> type, AstraListener listener) {
        List<AstraListener> list = listeners.get(type);
        if (list == null) {
            list = new ArrayList<AstraListener>();
            listeners.put(type, list);
        }
        list.add(listener);
    }

    public void unregister(AstraListener listener) {
        for (List<AstraListener> list : listeners.values()) {
            list.remove(listener);
        }
    }

    public <T extends AstraEvent> T fire(T event) {
        List<AstraListener> list = listeners.get(event.getClass());
        if (list == null) {
            return event;
        }
        for (AstraListener listener : list) {
            try {
                listener.onEvent(event);
            } catch (Exception e) {
                plugin.getLogger().warning("Event listener failed: " + e.getMessage());
            }
            if (event.isCancelled()) {
                break;
            }
        }
        return event;
    }
}
