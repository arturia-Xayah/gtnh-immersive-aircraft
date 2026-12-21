package immersive_aircraft.backport.sync;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.DataWatcher;

/** Watcher IDs are allocated per inheritance chain, above vanilla Entity's IDs. */
public final class EntityDataManager {

    private static final Map<Class<?>, Integer> LAST = new HashMap<>();
    private final DataWatcher watcher;

    public EntityDataManager(DataWatcher watcher) {
        this.watcher = watcher;
    }

    public static synchronized <T> DataParameter<T> createKey(Class<?> owner, Class<T> type) {
        int id = 9;
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            Integer last = LAST.get(c);
            if (last != null) id = Math.max(id, last + 1);
        }
        if (id > 31) throw new IllegalStateException("Aircraft DataWatcher exhausted");
        LAST.put(owner, id);
        return new DataParameter<>(id, type);
    }

    public <T> void register(DataParameter<T> key, T value) {
        watcher.addObject(key.id, encode(value));
    }

    public <T> void set(DataParameter<T> key, T value) {
        watcher.updateObject(key.id, encode(value));
    }

    @SuppressWarnings("unchecked")
    public <T> T get(DataParameter<T> key) {
        Object value = key.type == String.class ? watcher.getWatchableObjectString(key.id)
            : key.type == Boolean.class ? Boolean.valueOf(watcher.getWatchableObjectByte(key.id) != 0)
                : key.type == Float.class ? Float.valueOf(watcher.getWatchableObjectFloat(key.id))
                    : (Object) Integer.valueOf(watcher.getWatchableObjectInt(key.id));
        return (T) value;
    }

    private Object encode(Object value) {
        return value instanceof Boolean ? Byte.valueOf((byte) ((Boolean) value ? 1 : 0)) : value;
    }
}
