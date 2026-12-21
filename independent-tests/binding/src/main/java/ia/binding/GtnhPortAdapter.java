package ia.binding;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.network.INetHandler;
import net.minecraft.world.WorldServer;
import cpw.mods.fml.common.network.FMLEmbeddedChannel;
import cpw.mods.fml.common.network.FMLOutboundHandler;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.internal.FMLProxyPacket;
import cpw.mods.fml.relauncher.Side;
import ia.independent.server.BackendAdapter;
import immersive_aircraft.Main;
import immersive_aircraft.backport.Vec3d;
import immersive_aircraft.cobalt.network.Message;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.InventoryVehicleEntity;
import immersive_aircraft.entity.SeatEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.network.c2s.CommandMessage;
import immersive_aircraft.network.c2s.ControlMessage;
import immersive_aircraft.resources.AircraftData;
import immersive_aircraft.screen.VehicleScreenHandler;

/** Binding only; all test cases, observations and expected outcomes are authored independently. */
public final class GtnhPortAdapter implements BackendAdapter {
    private final Map<Map<String,Float>,Float> wind = new java.util.IdentityHashMap<>();
    private boolean leased;

    @Override public Map<String,String> identity() {
        Map<String,String> info = new LinkedHashMap<>();
        info.put("adapter", getClass().getName());
        info.put("ingress", "registered FML codec + server handler + natural server tick queue");
        info.put("network_scope", "in-process FML channels, FakePlayer; no client/socket");
        info.put("fixture", "one-time engine/fuel setup; wind-only property suppression restored on close");
        return info;
    }

    @Override public AutoCloseable beginSession(WorldServer world) throws Exception {
        if (leased) throw new IllegalStateException("Session already active");
        final Config config = Config.getInstance();
        final Map<Field,Object> saved = new LinkedHashMap<>();
        String[] names = {"windClearWeather", "windRainWeather", "windThunderWeather", "fuelConsumption",
            "defaultCanEnter", "canEnter", "validDimensions", "collisionDamage", "enableCrashExplosion",
            "regenerateHealthEveryNTicks"};
        for (String name : names) { Field f=Config.class.getField(name); saved.put(f,f.get(config)); }
        leased = true;
        AutoCloseable lease = new AutoCloseable() {
            @Override public void close() throws Exception {
                try {
                    for (Map.Entry<Field,Object> e:saved.entrySet()) e.getKey().set(config,e.getValue());
                    for (Map.Entry<Map<String,Float>,Float> e:wind.entrySet()) {
                        if (e.getValue()==null) e.getKey().remove("wind");
                        else e.getKey().put("wind",e.getValue());
                    }
                } finally { wind.clear(); leased=false; }
            }
        };
        try {
            config.windClearWeather=config.windRainWeather=config.windThunderWeather=0;
            config.fuelConsumption=0;
            config.defaultCanEnter=false;
            config.canEnter=new java.util.HashMap<>();
            config.validDimensions=new java.util.HashMap<>();
            config.collisionDamage=false;
            config.enableCrashExplosion=false;
            config.regenerateHealthEveryNTicks=0;
            return lease;
        } catch (Throwable failure) { lease.close(); throw failure; }
    }

    @Override public Entity createAircraft(WorldServer world, Aircraft model) throws Exception {
        Entity entity=EntityList.createEntityByName(Main.MOD_ID+"."+Main.MOD_ID+"."+model.id,world);
        if (!(entity instanceof EngineAircraft)) throw new IllegalStateException("Missing registered aircraft: "+model.id);
        if (!leased) throw new IllegalStateException("Fixture requires active settings lease");
        Map<String,Float> properties=AircraftData.of((InventoryVehicleEntity)entity).properties;
        if (!wind.containsKey(properties)) { wind.put(properties,properties.get("wind")); properties.put("wind",0f); }
        return entity;
    }

    @Override public void prepareFixture(Entity entity, boolean powered) throws Exception {
        EngineAircraft plane=(EngineAircraft)entity;
        plane.setHealth(1);
        IInventory inventory=plane.getInventory();
        for(int i=0;i<inventory.getSizeInventory();i++) inventory.setInventorySlotContents(i,null);
        // Setup-only private fuel storage. No controller or motion is substituted.
        Field fuel=EngineAircraft.class.getDeclaredField("fuel"); fuel.setAccessible(true);
        Arrays.fill((int[])fuel.get(plane),10000);
        Entity pilot=plane.getControllingPassenger();
        if(pilot instanceof EntityPlayerMP) ((EntityPlayerMP)pilot).getFoodStats().addStats(20,1);
        float power=powered?1:0;
        plane.setEngineTarget(power);
        plane.enginePower.update(power);
        plane.enginePower.decay(power,1);
        plane.engineSpinUpStrength=0;
    }

    @Override public Entity seatEntity(Entity aircraft, int index) throws Exception {
        for(Object loaded:aircraft.worldObj.loadedEntityList) if(loaded instanceof SeatEntity) {
            SeatEntity seat=(SeatEntity)loaded;
            if(!seat.isDead && seat.getVehicle()==aircraft && seat.getSeatOrder()==index) return seat;
        }
        return null;
    }

    @Override public void submitControl(EntityPlayerMP actor, Entity aircraft, Control action) throws Exception {
        float x=action==Control.LEFT?1:action==Control.RIGHT?-1:0;
        float y=action==Control.UP?1:action==Control.DOWN?-1:0;
        float z=action==Control.FORWARD?1:action==Control.BACKWARD?-1:0;
        send(actor,new ControlMessage(x,y,z));
    }

    @Override public void requestDismount(EntityPlayerMP actor, Entity aircraft) throws Exception {
        send(actor,new CommandMessage(CommandMessage.Key.DISMOUNT,Vec3d.ZERO));
    }

    @Override public void requestSeat(EntityPlayerMP actor, Entity aircraft, int index) throws Exception {
        send(actor,new immersive_aircraft.network.c2s.SeatChangeMessage(aircraft.getEntityId(),index));
    }

    @Override public IInventory inventory(Entity aircraft) { return ((InventoryVehicleEntity)aircraft).getInventory(); }
    @Override public Container createContainer(EntityPlayerMP player, Entity aircraft) {
        return new VehicleScreenHandler(player.inventory,(InventoryVehicleEntity)aircraft);
    }

    private static void send(EntityPlayerMP actor, Message message) throws Exception {
        FMLEmbeddedChannel out=NetworkRegistry.INSTANCE.getChannel(Main.SHORT_MOD_ID,Side.CLIENT);
        FMLEmbeddedChannel in=NetworkRegistry.INSTANCE.getChannel(Main.SHORT_MOD_ID,Side.SERVER);
        INetHandler previousHandler=in.attr(NetworkRegistry.NET_HANDLER).get();
        FMLOutboundHandler.OutboundTarget previousTarget=out.attr(FMLOutboundHandler.FML_MESSAGETARGET).get();
        try {
            in.attr(NetworkRegistry.NET_HANDLER).set(actor.playerNetServerHandler);
            out.attr(FMLOutboundHandler.FML_MESSAGETARGET).set(FMLOutboundHandler.OutboundTarget.NOWHERE);
            out.writeOutbound(message);
            Object encoded=out.readOutbound();
            if (!(encoded instanceof FMLProxyPacket)) throw new IllegalStateException("Registered FML codec produced no packet");
            in.writeInbound(encoded);
            // Deliberately leave the production work queue to its real ServerTick listener.
        } finally {
            in.attr(NetworkRegistry.NET_HANDLER).set(previousHandler);
            out.attr(FMLOutboundHandler.FML_MESSAGETARGET).set(previousTarget);
        }
    }
}
