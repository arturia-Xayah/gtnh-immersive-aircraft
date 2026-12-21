package immersive_aircraft.backport;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;

import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

import immersive_aircraft.entity.misc.SparseSimpleInventory;

public class InventoryTest {

    private static final net.minecraft.item.Item COAL = new net.minecraft.item.Item();

    @Test
    public void emptyAndClearKeepSlotLayout() {
        SparseSimpleInventory inv = new SparseSimpleInventory(4);
        assertNull(inv.getStack(0));
        assertNull(inv.decrStackSize(0, 3));
        inv.setStack(1, new ItemStack(COAL, 3));
        inv.clear();
        assertEquals(4, inv.size());
        assertTrue(inv.isEmpty());
        inv.setStack(3, new ItemStack(COAL));
        assertNotNull(inv.getStack(3));
    }

    @Test
    public void decrementAndClosingRemoveExactlyOnce() {
        SparseSimpleInventory inv = new SparseSimpleInventory(4);
        inv.setStack(2, new ItemStack(COAL, 12, 1));
        assertEquals(5, inv.decrStackSize(2, 5).stackSize);
        assertEquals(7, inv.getStack(2).stackSize);
        assertNull(inv.decrStackSize(2, 0));
        assertEquals(7, inv.getStackInSlotOnClosing(2).stackSize);
        assertNull(inv.getStack(2));
    }

    @Test
    public void reverseMergeRespectsFilterAndCapacityAcrossBothPhases() {
        SparseSimpleInventory inv = new SparseSimpleInventory(4);
        Slot denied = new Slot(inv, 3, 0, 0) {

            @Override
            public boolean isItemValid(ItemStack stack) {
                return false;
            }
        };
        Slot single = new Slot(inv, 2, 0, 0) {

            @Override
            public int getSlotStackLimit() {
                return 1;
            }
        };
        inv.setStack(3, new ItemStack(COAL, 1));
        ItemStack source = new ItemStack(COAL, 4);
        assertTrue(
            InventoryTransfers.merge(
                source,
                Arrays.asList(new Slot(inv, 0, 0, 0), new Slot(inv, 1, 0, 0), single, denied),
                0,
                4,
                true));
        assertEquals(1, inv.getStack(3).stackSize);
        assertEquals(1, inv.getStack(2).stackSize);
        assertEquals(3, inv.getStack(1).stackSize);
        assertNull(inv.getStack(0));
        assertEquals(0, source.stackSize);
    }

    @Test
    public void mergeDoesNotCombineDifferentTagsOrOverfill() {
        SparseSimpleInventory inv = new SparseSimpleInventory(2);
        inv.setStack(0, new ItemStack(COAL, 63));
        inv.setStack(1, new ItemStack(COAL, 64));
        ItemStack source = new ItemStack(COAL, 4);
        source.setTagCompound(new NBTTagCompound());
        source.getTagCompound()
            .setString("label", "unique");
        assertFalse(
            InventoryTransfers
                .merge(source, Arrays.asList(new Slot(inv, 0, 0, 0), new Slot(inv, 1, 0, 0)), 0, 2, false));
        source.setTagCompound(null);
        assertTrue(
            InventoryTransfers
                .merge(source, Arrays.asList(new Slot(inv, 0, 0, 0), new Slot(inv, 1, 0, 0)), 0, 2, false));
        assertEquals(3, source.stackSize);
        assertEquals(64, inv.getStack(0).stackSize);
    }

    @Test
    public void cargoStorageSurvivesSaveAndReloadIncludingSidePanels() throws Exception {
        net.minecraft.item.Item item = new net.minecraft.item.Item();
        // In the headless JVM there is no LaunchClassLoader or active mod container.
        Object registry = net.minecraft.item.Item.itemRegistry;
        java.lang.reflect.Method register = registry.getClass()
            .getDeclaredMethod("addObjectRaw", int.class, String.class, Object.class);
        register.setAccessible(true);
        register.invoke(registry, 24561, "immersive_aircraft:test_cargo", item);
        immersive_aircraft.entity.misc.VehicleInventoryDescription layout = immersive_aircraft.resources.AircraftData
            .get("cargo_airship").inventory;
        java.util.List<immersive_aircraft.entity.misc.VehicleInventoryDescription.Slot> storage = layout
            .getSlots(immersive_aircraft.entity.misc.VehicleInventoryDescription.SlotType.INVENTORY);
        assertEquals(80, storage.size());
        SparseSimpleInventory original = new SparseSimpleInventory(layout.getInventorySize());
        for (immersive_aircraft.entity.misc.VehicleInventoryDescription.Slot slot : storage) {
            ItemStack stack = new ItemStack(item, 1 + slot.index % 64, slot.index);
            stack.setTagCompound(new NBTTagCompound());
            stack.getTagCompound()
                .setInteger("id", slot.index);
            original.setStack(slot.index, stack);
        }
        SparseSimpleInventory restored = new SparseSimpleInventory(layout.getInventorySize());
        restored.readNbt(original.writeNbt(new net.minecraft.nbt.NBTTagList()));
        for (immersive_aircraft.entity.misc.VehicleInventoryDescription.Slot slot : storage)
            assertTrue(ItemStack.areItemStacksEqual(original.getStack(slot.index), restored.getStack(slot.index)));
    }
}
