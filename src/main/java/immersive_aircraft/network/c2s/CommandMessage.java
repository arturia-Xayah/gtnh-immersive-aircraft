package immersive_aircraft.network.c2s;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.VehicleEntity;

public class CommandMessage extends Message {

    private SeatContext context;

    public CommandMessage from(immersive_aircraft.entity.VehicleEntity vehicle, net.minecraft.entity.Entity operator) {
        context = new SeatContext(vehicle, operator);
        return this;
    }

    private Key key;
    private double fx;
    private double fy;
    private double fz;

    public CommandMessage() {}

    public CommandMessage(Key key, Vec3d velocity) {
        this.key = key;
        this.fx = velocity.x;
        this.fy = velocity.y;
        this.fz = velocity.z;
    }

    @Override
    protected void decode(PacketBuffer b) {
        int ordinal = b.readInt();
        key = ordinal >= 0 && ordinal < Key.values().length ? Key.values()[ordinal] : null;
        fx = b.readDouble();
        fy = b.readDouble();
        fz = b.readDouble();
        context = SeatContext.read(b);
    }

    @Override
    public void encode(PacketBuffer b) {
        b.writeInt(key.ordinal());
        b.writeDouble(fx);
        b.writeDouble(fy);
        b.writeDouble(fz);
        if (context != null) context.write(b);
    }

    @Override
    public void receive(EntityPlayer e) {
        if (context != null && !context.matches(e)) return;
        immersive_aircraft.Main.LOGGER.info(
            "[IA control] Server command {} mount={}",
            key,
            e.ridingEntity == null ? "none"
                : e.ridingEntity.getClass()
                    .getSimpleName());
        if (key == Key.DISMOUNT && e.ridingEntity instanceof immersive_aircraft.entity.SeatEntity
            && ((immersive_aircraft.entity.SeatEntity) e.ridingEntity).getVehicle() == null) {
            e.mountEntity(null);
            return;
        }
        net.minecraft.entity.Entity root = VehicleEntity.rootVehicle(e);
        if (!(root instanceof VehicleEntity)) return;
        VehicleEntity vehicle = (VehicleEntity) root;
        if (!vehicle.isPassenger(e)) return;
        if (key == Key.DISMOUNT) {
            vehicle.dismountPassenger(e);
            vehicle.chill();
        } else if (key == Key.BOOST) {
            if (vehicle.getControllingPassenger() == e && vehicle.canBoost()) vehicle.boost();
        } else if (key == Key.INVENTORY && vehicle instanceof InventoryVehicleEntity && e instanceof EntityPlayerMP) {
            ((InventoryVehicleEntity) vehicle).openInventory((EntityPlayerMP) e);
        }
    }

    public enum Key {
        DISMOUNT,
        INVENTORY,
        BOOST,
        DAMAGE
    }
}
