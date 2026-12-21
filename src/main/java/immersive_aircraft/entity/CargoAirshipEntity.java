package immersive_aircraft.entity;

import net.minecraft.item.Item;
import net.minecraft.world.World;

import immersive_aircraft.Items;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;

public class CargoAirshipEntity extends AirshipEntity {

    private static final VehicleInventoryDescription inventoryDescription = new VehicleInventoryDescription()
        .addSlot(VehicleInventoryDescription.SlotType.BOILER, 8 + 9, 8 + 36)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 8 + 18 * 2 + 6, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.WEAPON, 8 + 18 * 2 + 28, 8 + 6)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 6, 8 + 6 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.UPGRADE, 8 + 18 * 2 + 28, 8 + 6 + 22)
        .addSlot(VehicleInventoryDescription.SlotType.BANNER, 8 + 18 * 2 + 6, 8 + 6 + 22 * 2)
        .addSlot(VehicleInventoryDescription.SlotType.DYE, 8 + 18 * 2 + 28, 8 + 6 + 22 * 2)
        .addSlots(VehicleInventoryDescription.SlotType.INVENTORY, 8 + 18 * 5, 8, 4, 4)
        .addBoxedSlots(VehicleInventoryDescription.SlotType.INVENTORY, -8 - 18 * 4, 8, 4, 4)
        .addBoxedSlots(VehicleInventoryDescription.SlotType.INVENTORY, 186, 8, 4, 4)
        .addBoxedSlots(VehicleInventoryDescription.SlotType.INVENTORY, -8 - 18 * 4, 8 + 18 * 4 + 16, 4, 4)
        .addBoxedSlots(VehicleInventoryDescription.SlotType.INVENTORY, 186, 8 + 18 * 4 + 16, 4, 4)
        .build();

    @Override
    public VehicleInventoryDescription getInventoryDescription() {
        return immersive_aircraft.resources.AircraftData.of(this).inventory;
    }

    public CargoAirshipEntity(World worldObj) {
        super(worldObj);
        // 1.16 EntityType dimensions: 1.75 x 2.5, fire immune
        setSize(1.75f, 3.0f);
        isImmuneToFire = false;
    }

    @Override
    protected float getBaseFuelConsumption() {
        return getProperties().get(immersive_aircraft.item.upgrade.AircraftStat.FUEL);
    }

    @Override
    public Item asItem() {
        return Items.CARGO_AIRSHIP.get();
    }

}
