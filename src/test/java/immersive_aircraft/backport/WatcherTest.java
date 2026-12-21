package immersive_aircraft.backport;

import static org.junit.Assert.assertEquals;

import net.minecraft.entity.Entity;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import immersive_aircraft.backport.sync.DataParameter;
import immersive_aircraft.backport.sync.DataSerializers;
import immersive_aircraft.backport.sync.EntityDataManager;

public class WatcherTest {

    static class Dummy extends Entity {

        Dummy() {
            super(null);
        }

        @Override
        protected void entityInit() {}

        @Override
        protected void readEntityFromNBT(NBTTagCompound n) {}

        @Override
        protected void writeEntityToNBT(NBTTagCompound n) {}
    }

    static class Parent {
    }

    static class Left extends Parent {
    }

    static class Right extends Parent {
    }

    @Test
    public void watcherKeepsBoxedTypesAndInheritanceSlots() {
        DataParameter<Integer> parent = EntityDataManager.createKey(Parent.class, DataSerializers.VARINT);
        DataParameter<Boolean> left = EntityDataManager.createKey(Left.class, DataSerializers.BOOLEAN);
        DataParameter<Float> right = EntityDataManager.createKey(Right.class, DataSerializers.FLOAT);
        EntityDataManager a = new EntityDataManager(new Dummy().getDataWatcher());
        EntityDataManager b = new EntityDataManager(new Dummy().getDataWatcher());
        a.register(parent, 37);
        a.register(left, false);
        b.register(parent, 12);
        b.register(right, 0.75f);
        a.set(left, true);
        b.set(right, 0.5f);
        assertEquals(Integer.valueOf(37), a.get(parent));
        assertEquals(Boolean.TRUE, a.get(left));
        assertEquals(Float.valueOf(0.5f), b.get(right));
        assertEquals(Integer.valueOf(12), b.get(parent));
    }
}
