package immersive_aircraft.network.c2s;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;

import immersive_aircraft.backport.MathHelper;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.entity.EngineAircraft;

public class EnginePowerMessage extends Message {

    private float engineTarget;

    public EnginePowerMessage() {}

    public EnginePowerMessage(float engineTarget) {
        this.engineTarget = engineTarget;
    }

    @Override
    protected void decode(PacketBuffer b) {
        engineTarget = b.readFloat();
    }

    @Override
    public void encode(PacketBuffer b) {
        b.writeFloat(engineTarget);
    }

    @Override
    public void receive(EntityPlayer e) {
        // the value comes straight from the client
        if (!Float.isFinite(engineTarget)) {
            return;
        }
        if (immersive_aircraft.entity.VehicleEntity.rootVehicle(e) instanceof EngineAircraft) {
            EngineAircraft entity = (EngineAircraft) immersive_aircraft.entity.VehicleEntity.rootVehicle(e);
            if (entity.getControllingPassenger() != e) return;
            entity.setEngineTarget(MathHelper.clamp(engineTarget, 0.0f, 1.0f));
        }
    }
}
