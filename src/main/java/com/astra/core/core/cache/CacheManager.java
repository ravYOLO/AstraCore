package com.astra.core.core.cache;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class CacheManager {

    private final Map<String, Cache<?, ?>> caches = new LinkedHashMap<String, Cache<?, ?>>();

    public <K, V> Cache<K, V> create(String id) {
        Cache<K, V> cache = new Cache<K, V>();
        caches.put(id, cache);
        return cache;
    }

    public Cache<?, ?> get(String id) {
        return caches.get(id);
    }

    public Collection<Cache<?, ?>> getCaches() {
        return caches.values();
    }

    public void clearAll() {
        for (Cache<?, ?> cache : caches.values()) {
            cache.clear();
        }
    }

    public static class Cache<K, V> {

        private final ConcurrentHashMap<K, V> map = new ConcurrentHashMap<K, V>();

        public V get(K key) {
            return map.get(key);
        }

        public V put(K key, V value) {
            return map.put(key, value);
        }

        public V remove(K key) {
            return map.remove(key);
        }

        public boolean contains(K key) {
            return map.containsKey(key);
        }

        public Map<K, V> snapshot() {
            return new ConcurrentHashMap<K, V>(map);
        }

        public void clear() {
            map.clear();
        }

        public int size() {
            return map.size();
        }
    }
}
