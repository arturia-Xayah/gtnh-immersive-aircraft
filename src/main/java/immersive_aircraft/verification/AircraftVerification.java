package immersive_aircraft.verification;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayerFactory;

import com.google.gson.GsonBuilder;
import com.mojang.authlib.GameProfile;

import immersive_aircraft.Items;
import immersive_aircraft.Main;
import immersive_aircraft.Recipes;
import immersive_aircraft.entity.AircraftEntity;
import immersive_aircraft.entity.AirshipEntity;
import immersive_aircraft.entity.BambooHopperEntity;
import immersive_aircraft.entity.BiplaneEntity;
import immersive_aircraft.entity.CargoAirshipEntity;
import immersive_aircraft.entity.EngineAircraft;
import immersive_aircraft.entity.GyrodyneEntity;
import immersive_aircraft.entity.QuadrocopterEntity;
import immersive_aircraft.entity.SeatEntity;
import immersive_aircraft.entity.VehicleEntity;
import immersive_aircraft.entity.WarshipEntity;
import immersive_aircraft.entity.misc.VehicleInventoryDescription;
import immersive_aircraft.network.c2s.ControlMessage;

/** Opt-in development command, registered only with -Dimmersive_aircraft.verify=true. */
public final class AircraftVerification extends CommandBase {

    @Override
    public String getCommandName() {
        return "ia_verify";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "ia_verify";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 4;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        List<String> passed = new ArrayList<>();
        Map<String, Object> report = new LinkedHashMap<>();
        List<Entity> cleanup = new ArrayList<>();
        WorldServer world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        try {
            ControlRouteVerification.run(world, cleanup, passed);
            check(Recipes.registeredCount == 27, "all 27 official recipes registered", passed);
            net.minecraft.item.Item tipped = (net.minecraft.item.Item) net.minecraft.item.Item.itemRegistry
                .getObject("etfuturum:tipped_arrow");
            check(tipped != null, "Et Futurum tipped-arrow registry mapping", passed);
            Entity arrow = immersive_aircraft.backport.ArrowFactory.create(world, new ItemStack(tipped, 1, 8194));
            cleanup.add(arrow);
            check(
                arrow.getClass()
                    .getName()
                    .equals("ganymedes01.etfuturum.entities.EntityTippedArrow"),
                "Et Futurum tipped-arrow factory",
                passed);
            net.minecraft.item.Item banner = (net.minecraft.item.Item) net.minecraft.item.Item.itemRegistry
                .getObject("etfuturum:banner");
            check(
                banner != null && immersive_aircraft.backport.BannerData.parse(new ItemStack(banner, 1, 3))
                    .size() == 1,
                "Et Futurum banner NBT mapping",
                passed);
            List<AircraftEntity> aircraft = Arrays.asList(
                new AirshipEntity(world),
                new BiplaneEntity(world),
                new CargoAirshipEntity(world),
                new GyrodyneEntity(world),
                new QuadrocopterEntity(world),
                new WarshipEntity(world),
                new BambooHopperEntity(world));
            for (AircraftEntity a : aircraft) {
                cleanup.add(a);
                a.setPosition(8, 200, 8);
                ItemStack cargo = new ItemStack(net.minecraft.init.Items.coal, 12, 1);
                cargo.setTagCompound(new NBTTagCompound());
                cargo.getTagCompound()
                    .setString("AircraftTest", "preserved");
                a.getInventory()
                    .setStack(0, cargo);
                a.setCustomName(
                    "IA test " + a.getClass()
                        .getSimpleName());
                NBTTagCompound saved = new NBTTagCompound();
                a.writeToNBT(saved);
                AircraftEntity restored = a.getClass()
                    .getConstructor(net.minecraft.world.World.class)
                    .newInstance(world);
                cleanup.add(restored);
                restored.readFromNBT(saved);
                check(
                    ItemStack.areItemStacksEqual(
                        cargo,
                        restored.getInventory()
                            .getStack(0)),
                    a.getClass()
                        .getSimpleName() + " inventory/NBT round trip",
                    passed);
                check(
                    restored.getCustomName()
                        .equals(a.getCustomName()),
                    a.getClass()
                        .getSimpleName() + " custom name NBT",
                    passed);
                ItemStack packed = new ItemStack(a.asItem());
                a.addItemTag(packed);
                restored.getInventory()
                    .clear();
                restored.readItemTag(packed);
                check(
                    ItemStack.areItemStacksEqual(
                        cargo,
                        restored.getInventory()
                            .getStack(0))
                        && restored.getCustomName()
                            .equals(a.getCustomName()),
                    a.getClass()
                        .getSimpleName() + " item name and inventory round trip",
                    passed);
                check(
                    restored.getDamageWobbleTicks() == 0 && restored.getBoost() == 0,
                    a.getClass()
                        .getSimpleName() + " DataWatcher types",
                    passed);
                restored.getInventory()
                    .clear();
                tick(restored);
                check(
                    restored.getInventory()
                        .size()
                        == a.getInventoryDescription()
                            .getInventorySize(),
                    a.getClass()
                        .getSimpleName() + " empty inventory tick",
                    passed);
            }
            AirshipEntity plane = new AirshipEntity(world);
            cleanup.add(plane);
            plane.setPosition(8, 200, 8);
            world.getChunkFromBlockCoords(8, 8);
            check(world.spawnEntityInWorld(plane), "aircraft spawn", passed);
            EntityPlayerMP pilot = FakePlayerFactory
                .get(world, new GameProfile(UUID.fromString("a9084fd7-9bf8-4814-a4b0-d2fa9e6f7881"), "IA_VerifyPilot"));
            EntityPlayerMP passenger = FakePlayerFactory.get(
                world,
                new GameProfile(UUID.fromString("c9521d13-47c7-4d95-92c4-cb16fb751e5b"), "IA_VerifyPassenger"));
            // Forge FakePlayer has no connection. Install a packet sink for vanilla's
            // mount notification; this deliberately does not simulate a real client.
            attachFakeConnection(pilot);
            attachFakeConnection(passenger);
            pilot.mountEntity(null);
            passenger.mountEntity(null);
            check(plane.board(pilot), "pilot boards independent seat", passed);
            cleanup.add(pilot.ridingEntity);
            check(VehicleEntity.rootVehicle(pilot) == plane, "seat resolves aircraft root", passed);
            if (plane.board(passenger)) {
                cleanup.add(passenger.ridingEntity);
                check(
                    plane.getPassengers()
                        .size() == 2 && plane.getControllingPassenger() == pilot,
                    "multiple passengers preserve pilot order",
                    passed);
            } else throw new AssertionError("Airship second seat missing");
            NBTTagCompound savedSeat = new NBTTagCompound();
            pilot.ridingEntity.writeToNBT(savedSeat);
            SeatEntity restoredSeat = new SeatEntity(world);
            cleanup.add(restoredSeat);
            restoredSeat.readFromNBT(savedSeat);
            check(restoredSeat.getVehicle() == plane, "saved seat rebinds parent by UUID", passed);
            pilot.setSneaking(true);
            pilot.updateRidden();
            check(
                VehicleEntity.rootVehicle(pilot) == plane,
                "sneak/throttle-down does not dismount (active Mixin)",
                passed);
            for (VehicleInventoryDescription.Slot slot : plane.getInventoryDescription()
                .getSlots(VehicleInventoryDescription.SlotType.BOILER))
                plane.getInventory()
                    .setStack(slot.index, new ItemStack(net.minecraft.init.Items.coal, 8));
            tick(plane);
            check(plane.getFuelUtilization() > 0, "server refuels from boiler", passed);
            new ControlMessage(1, 1, 1).receive(passenger);
            tick(plane);
            check(plane.pressingInterpolatedX.getValue() == 0, "passenger cannot control pilot steering", passed);
            new ControlMessage(Float.NaN, Float.POSITIVE_INFINITY, 0).receive(pilot);
            tick(plane);
            check(Float.isFinite(plane.getEngineTarget()), "non-finite controls rejected", passed);
            for (int tick = 0; tick < 80; tick++) {
                new ControlMessage(0.2f, 1, 1).receive(pilot);
                tick(plane);
            }
            check(
                plane.getEngineTarget() > 0.9f && plane.getVelocity()
                    .length() > 0.01,
                "server controls accelerate aircraft",
                passed);
            check(Double.isFinite(plane.posX) && Float.isFinite(plane.rotationPitch), "flight remains finite", passed);
            NBTTagCompound before = new NBTTagCompound();
            plane.writeToNBT(before);
            for (int tick = 0; tick < 30; tick++) tick(plane);
            check(
                Math.abs(plane.pressingInterpolatedX.getValue()) < 0.01f,
                "control timeout clears stale steering",
                passed);
            NBTTagCompound after = new NBTTagCompound();
            plane.writeToNBT(after);
            check(
                !Arrays.equals(before.getIntArray("Fuel"), after.getIntArray("Fuel")),
                "fuel consumed on server",
                passed);
            Entity pilotSeat = pilot.ridingEntity;
            plane.setDead();
            check(
                pilot.ridingEntity == null && passenger.ridingEntity == null && pilotSeat.isDead,
                "destroying aircraft dismounts passengers and removes seats",
                passed);
            WarshipEntity warship = new WarshipEntity(world);
            cleanup.add(warship);
            warship.setPosition(8, 200, 8);
            world.spawnEntityInWorld(warship);
            check(warship.board(pilot) && warship.board(passenger), "warship pilot and turret gunner board", passed);
            cleanup.add(pilot.ridingEntity);
            cleanup.add(passenger.ridingEntity);
            check(
                warship.getTurret()
                    .getOperator() == passenger,
                "turret attributes ammunition and projectiles to gunner",
                passed);
            warship.updatePassenger(passenger);
            tick(warship);
            check(warship.getTurretGunner() == passenger, "warship server gunner orientation tick", passed);
            pilot.mountEntity(null);
            check(
                warship.getControllingPassenger() == null && warship.getTurretGunner() == passenger,
                "gunner keeps seat and cannot inherit pilot controls on dismount",
                passed);
            check(
                warship.board(pilot) && warship.getControllingPassenger() == pilot
                    && warship.getTurretGunner() == passenger,
                "boarding reuses vacant pilot seat without moving gunner",
                passed);
            cleanup.add(pilot.ridingEntity);
            verifyHealth(world, pilot, cleanup, passed);
            verifyHitboxes(world, cleanup, passed);
            verifyWeaponFiring(world, pilot, passenger, cleanup, passed);
            verifyContent(world, cleanup, passed, report);
            verifyNativePhysics(world, cleanup, passed, report);
            verifyDimensionTransfer(world, cleanup, passed);
            report.put("recipe_mappings", Recipes.ingredientMappings);
            report.put("passed", true);
        } catch (Throwable error) {
            report.put("passed", false);
            report.put("failure", error.toString());
            Main.LOGGER.error("Aircraft verification failed", error);
        } finally {
            for (Entity entity : cleanup) if (entity != null) entity.setDead();
            report.put("checks", passed);
            report.put("graphical_client_started", false);
            report.put("scope", "GTNH 2.9.1 dedicated-server command; fake players, not networked clients");
            String json = new GsonBuilder().setPrettyPrinting()
                .create()
                .toJson(report);
            try {
                Files.write(Paths.get("aircraft-verification.json"), json.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ex) {
                Main.LOGGER.error("Could not write verification report", ex);
            }
            Main.LOGGER.info("[IA_VERIFY] " + json);
            sender.addChatMessage(
                new ChatComponentText("IA verification: " + report.get("passed") + " (" + passed.size() + " checks)"));
        }
    }

    private static void verifyWeaponFiring(WorldServer world, EntityPlayerMP pilot, EntityPlayerMP outsider,
        List<Entity> cleanup, List<String> passed) {
        AirshipEntity plane = new AirshipEntity(world);
        cleanup.add(plane);
        plane.setPosition(8, 230, 8);
        world.spawnEntityInWorld(plane);
        pilot.mountEntity(null);
        plane.board(pilot);
        immersive_aircraft.entity.misc.WeaponMount mount = immersive_aircraft.entity.misc.WeaponMount.EMPTY;
        immersive_aircraft.entity.weapon.BulletWeapon[] weapons = {
            new immersive_aircraft.entity.weapon.HeavyCrossbow(
                plane,
                new ItemStack(Items.HEAVY_CROSSBOW.get()),
                mount,
                0),
            new immersive_aircraft.entity.weapon.RotaryCannon(
                plane,
                new ItemStack(Items.ROTARY_CANNON.get()),
                mount,
                0),
            new immersive_aircraft.entity.weapon.BombBay(plane, new ItemStack(Items.BOMB_BAY.get()), mount, 0) };
        ItemStack[] ammunition = { new ItemStack(net.minecraft.init.Items.arrow, 2),
            new ItemStack(net.minecraft.init.Items.gunpowder, 2), new ItemStack(net.minecraft.init.Blocks.tnt, 2) };
        Class<?>[] projectiles = { net.minecraft.entity.projectile.EntityArrow.class,
            immersive_aircraft.entity.bullet.BulletEntity.class, immersive_aircraft.entity.bullet.TinyTNT.class };
        for (int i = 0; i < weapons.length; i++) {
            immersive_aircraft.entity.weapon.BulletWeapon weapon = weapons[i];
            plane.getInventory()
                .clear();
            plane.getInventory()
                .setStack(0, ammunition[i]);
            plane.getWeapons()
                .put(0, java.util.Collections.singletonList(weapon));
            java.util.Set<Object> before = new java.util.HashSet<>(world.loadedEntityList);
            immersive_aircraft.backport.Vec3d direction = new immersive_aircraft.backport.Vec3d(0, 0, 1);
            plane.fireWeapon(outsider, 0, 0, direction);
            check(
                ammunition[i].stackSize == 2 && world.loadedEntityList.size() == before.size(),
                weapon.getClass()
                    .getSimpleName() + " rejects non-operator fire",
                passed);
            plane.fireWeapon(pilot, 0, 0, direction);
            List<Entity> spawned = new ArrayList<>();
            for (Object value : world.loadedEntityList) if (!before.contains(value)) spawned.add((Entity) value);
            cleanup.addAll(spawned);
            check(
                ammunition[i].stackSize == 1 && spawned.size() == 1 && projectiles[i].isInstance(spawned.get(0)),
                weapon.getClass()
                    .getSimpleName() + " consumes ammo and spawns native projectile",
                passed);
            int count = world.loadedEntityList.size();
            plane.fireWeapon(pilot, 0, 0, direction);
            check(
                world.loadedEntityList.size() == count && ammunition[i].stackSize == 1,
                weapon.getClass()
                    .getSimpleName() + " enforces server cooldown",
                passed);
            if (spawned.get(0) instanceof net.minecraft.entity.projectile.EntityArrow) check(
                ((net.minecraft.entity.projectile.EntityArrow) spawned.get(0)).shootingEntity == pilot,
                "heavy crossbow credits its operator",
                passed);
        }
        immersive_aircraft.entity.bullet.TinyTNT tnt = new immersive_aircraft.entity.bullet.TinyTNT(world);
        cleanup.add(tnt);
        tnt.setPosition(8, 230, 8);
        tnt.setFuse(23);
        NBTTagCompound tag = new NBTTagCompound();
        tnt.writeToNBT(tag);
        immersive_aircraft.entity.bullet.TinyTNT restored = new immersive_aircraft.entity.bullet.TinyTNT(world);
        cleanup.add(restored);
        restored.readFromNBT(tag);
        tick(restored);
        check(
            restored.getFuse() == 22 && restored.getDataWatcher()
                .getWatchableObjectInt(10) == 22,
            "bomb fuse persists and updates synchronized watcher",
            passed);
        plane.setDead();
    }

    private static void verifyDimensionTransfer(WorldServer world, List<Entity> cleanup, List<String> passed) {
        AirshipEntity plane = new AirshipEntity(world);
        cleanup.add(plane);
        plane.setPosition(96, 100, 96);
        world.theChunkProviderServer.loadChunk(6, 6);
        world.spawnEntityInWorld(plane);
        net.minecraft.entity.passive.EntityPig pig = new net.minecraft.entity.passive.EntityPig(world);
        cleanup.add(pig);
        pig.setPosition(96, 100, 96);
        world.spawnEntityInWorld(pig);
        check(plane.boardAtSeat(pig, 1), "dimension fixture occupies passenger seat with vacant pilot", passed);
        java.util.UUID planeId = plane.getUniqueID(), riderId = pig.getUniqueID();
        plane.setCustomName("IA dimension transfer");
        plane.getInventory()
            .setStack(0, new ItemStack(net.minecraft.init.Items.coal, 3));
        plane.travelToDimension(-1);
        WorldServer target = MinecraftServer.getServer()
            .worldServerForDimension(-1);
        AirshipEntity arrived = null;
        Entity rider = null;
        for (Object value : target.loadedEntityList) {
            Entity entity = (Entity) value;
            if (planeId.equals(entity.getUniqueID()) && !entity.isDead) arrived = (AirshipEntity) entity;
            if (riderId.equals(entity.getUniqueID()) && !entity.isDead) rider = entity;
        }
        if (arrived != null) cleanup.add(arrived);
        if (rider != null) {
            cleanup.add(rider);
            cleanup.add(rider.ridingEntity);
        }
        check(
            plane.isDead && arrived != null
                && rider != null
                && arrived.getPassengerInSeat(0) == null
                && arrived.getPassengerInSeat(1) == rider,
            "native Nether transfer preserves vacant pilot and occupied passenger seat",
            passed);
        check(
            arrived.getCustomName()
                .equals("IA dimension transfer")
                && arrived.getInventory()
                    .getStack(0).stackSize == 3,
            "dimension transfer preserves name and aircraft inventory",
            passed);
        arrived.dismountPassenger(rider);
        check(
            rider.ridingEntity == null && !rider.boundingBox.intersectsWith(arrived.boundingBox),
            "dismount places rider outside aircraft central body",
            passed);
    }

    private static void verifyNativePhysics(WorldServer world, List<Entity> cleanup, List<String> passed,
        Map<String, Object> report) {
        RecordingAirship burning = new RecordingAirship(world);
        cleanup.add(burning);
        burning.fireContact();
        check(
            burning.getHealth() < 1 && !burning.isImmuneToFire(),
            "native fire contact reaches official aircraft health",
            passed);
        RecordingAirship resistant = new RecordingAirship(world);
        cleanup.add(resistant);
        java.util.Map<String, Float> properties = immersive_aircraft.resources.AircraftData.get("airship").properties;
        Float oldResistance = properties.put("fireResistance", 0.5f);
        try {
            resistant.fireContact();
            check(
                resistant.getHealth() > burning.getHealth() && resistant.getHealth() < 1,
                "configured fire resistance reduces native fire damage",
                passed);
        } finally {
            properties.put("fireResistance", oldResistance);
        }
        int x = 64, y = 200, z = 64;
        world.theChunkProviderServer.loadChunk(x >> 4, z >> 4);
        net.minecraft.block.Block previous = world.getBlock(x, y, z);
        int metadata = world.getBlockMetadata(x, y, z);
        try {
            // Resolve the live fluid registry, including GTNH water replacements.
            net.minecraft.block.Block water = net.minecraftforge.fluids.FluidRegistry.WATER.getBlock();
            report.put(
                "hopper_chunk",
                world.getChunkFromBlockCoords(x, z)
                    .getClass()
                    .getName());
            report.put("hopper_water_registry", net.minecraft.block.Block.blockRegistry.getNameForObject(water));
            report.put("hopper_water_placed", world.setBlock(x, y, z, water, 0, 2));
            check(
                world.getBlock(x, y, z)
                    .getMaterial()
                    .isLiquid(),
                "live GTNH water fixture is liquid",
                passed);
            RecordingHopper hopper = new RecordingHopper(world);
            cleanup.add(hopper);
            hopper.setPosition(x + 0.5, y + 0.25, z + 0.5);
            ++hopper.ticksExisted; // World advances the tick before physics; setSize can query gravity during
                                   // construction.
            report.put("hopper_fluid_height", hopper.getFluidHeight());
            report.put("hopper_gravity", hopper.gravity());
            report.put("hopper_bounds", hopper.boundingBox.toString());
            report.put(
                "hopper_water_block",
                world.getBlock(x, y, z)
                    .getClass()
                    .getName());
            check(
                hopper.getFluidHeight() > 0.5f && hopper.gravity() > 0 && hopper.worksUnderWater(),
                "bamboo hopper measures fluid surface and applies buoyancy",
                passed);
        } finally {
            world.setBlock(x, y, z, previous, metadata, 2);
        }
        AirshipEntity original = new AirshipEntity(world);
        cleanup.add(original);
        original.setPosition(80, 220, 80);
        SeatEntity seat = new SeatEntity(world, original, 1);
        cleanup.add(seat);
        NBTTagCompound planeTag = new NBTTagCompound(), seatTag = new NBTTagCompound();
        original.writeToNBT(planeTag);
        seat.writeToNBT(seatTag);
        AirshipEntity restored = new AirshipEntity(world);
        cleanup.add(restored);
        restored.readFromNBT(planeTag);
        world.theChunkProviderServer.loadChunk(5, 5);
        world.spawnEntityInWorld(restored);
        SeatEntity restoredSeat = new SeatEntity(world);
        cleanup.add(restoredSeat);
        restoredSeat.readFromNBT(seatTag);
        check(
            restored.getEntityId() != original.getEntityId() && restoredSeat.getVehicle() == restored
                && restoredSeat.getSeatOrder() == 1,
            "saved seat rebinds restored parent with changed runtime ID",
            passed);
    }

    private static final class RecordingHopper extends BambooHopperEntity {

        RecordingHopper(WorldServer world) {
            super(world);
        }

        float gravity() {
            return getGravity();
        }
    }

    private static void verifyContent(WorldServer world, List<Entity> cleanup, List<String> passed,
        Map<String, Object> report) {
        BiplaneEntity plane = new BiplaneEntity(world);
        cleanup.add(plane);
        int booster = plane.getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.BOOSTER)
            .get(0).index;
        ItemStack rocket = new ItemStack(net.minecraft.init.Items.fireworks, 3);
        immersive_aircraft.backport.Stacks.subOrCreate(rocket, "Fireworks")
            .setByte("Flight", (byte) 3);
        plane.getInventory()
            .setStack(booster, rocket);
        plane.boost();
        check(
            plane.getBoost() == 150 && rocket.stackSize == 2,
            "official firework duration and one-item consumption",
            passed);
        plane.boost();
        check(rocket.stackSize == 2, "active boost cannot consume extra rockets", passed);
        report.put(
            "gtnh_lava_bucket_burn_time",
            EngineAircraft.getItemFuelTime(new ItemStack(net.minecraft.init.Items.lava_bucket)));
        Integer oldFluid = immersive_aircraft.config.Config.getInstance().fluidFuelList.put("lava", 20000);
        try {
            net.minecraftforge.fluids.ItemFluidContainer tank = new net.minecraftforge.fluids.ItemFluidContainer(0)
                .setCapacity(2000);
            ItemStack filled = new ItemStack(tank);
            tank.fill(
                filled,
                new net.minecraftforge.fluids.FluidStack(net.minecraftforge.fluids.FluidRegistry.LAVA, 1500),
                true);
            immersive_aircraft.entity.misc.SparseSimpleInventory inventory = new immersive_aircraft.entity.misc.SparseSimpleInventory(
                1);
            inventory.setStack(0, filled);
            check(tank.getFluid(filled).amount == 1500, "Forge test container holds 1500 mB", passed);
            check(
                immersive_aircraft.backport.FluidFuel.fuelTime(filled) > 0 && tank.getFluid(filled).amount == 1500,
                "fluid fuel simulation preserves container",
                passed);
            check(
                immersive_aircraft.backport.FluidFuel.refuel(inventory, 0) > 0
                    && tank.getFluid(inventory.getStack(0)).amount == 500,
                "fluid fuel drains exactly one bucket and retains tank",
                passed);
            check(
                immersive_aircraft.backport.FluidFuel.refuel(inventory, 0) == 0
                    && tank.getFluid(inventory.getStack(0)).amount == 500,
                "partial bucket remains untouched",
                passed);
        } finally {
            if (oldFluid == null) immersive_aircraft.config.Config.getInstance().fluidFuelList.remove("lava");
            else immersive_aircraft.config.Config.getInstance().fluidFuelList.put("lava", oldFluid);
        }
        Integer previous = immersive_aircraft.config.Config.getInstance().fuelList.put("minecraft:coal", 7);
        check(
            EngineAircraft.getItemFuelTime(new ItemStack(net.minecraft.init.Items.coal)) == 7,
            "custom fuel overrides vanilla value",
            passed);
        if (previous == null) immersive_aircraft.config.Config.getInstance().fuelList.remove("minecraft:coal");
        else immersive_aircraft.config.Config.getInstance().fuelList.put("minecraft:coal", previous);
        io.netty.buffer.ByteBuf encoded = io.netty.buffer.Unpooled.buffer();
        immersive_aircraft.network.s2c.ServerSettingsMessage.capture()
            .toBytes(encoded);
        report.put("settings_packet_bytes", encoded.readableBytes());
        immersive_aircraft.network.s2c.ServerSettingsMessage decoded = new immersive_aircraft.network.s2c.ServerSettingsMessage();
        decoded.fromBytes(encoded.copy());
        io.netty.buffer.ByteBuf reencoded = io.netty.buffer.Unpooled.buffer();
        decoded.toBytes(reencoded);
        check(
            io.netty.buffer.ByteBufUtil.equals(encoded, reencoded),
            "authoritative aircraft/config/upgrade packet round trip",
            passed);
        decoded.receive(null);
        check(
            immersive_aircraft.item.upgrade.AircraftUpgrade.serverSnapshot()
                .entrySet()
                .size() == 11,
            "all eleven official upgrade definitions synced",
            passed);
        immersive_aircraft.resources.AircraftData.clearClient();
        immersive_aircraft.item.upgrade.AircraftUpgrade.clearClient();
        immersive_aircraft.config.Config.clearServer();
        io.netty.buffer.ByteBuf invalid = io.netty.buffer.Unpooled.buffer();
        invalid.writeInt(1024 * 1024 + 1);
        boolean rejected = false;
        try {
            new immersive_aircraft.network.s2c.ServerSettingsMessage().fromBytes(invalid);
        } catch (IllegalArgumentException expected) {
            rejected = true;
        }
        check(rejected, "oversized settings packet rejected", passed);
        net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(
            new net.minecraft.inventory.Container() {

                public boolean canInteractWith(net.minecraft.entity.player.EntityPlayer p) {
                    return true;
                }
            },
            2,
            2);
        ItemStack airship = new ItemStack(Items.AIRSHIP.get());
        airship.setStackDisplayName("Dyed test");
        grid.setInventorySlotContents(0, airship);
        grid.setInventorySlotContents(1, new ItemStack(net.minecraft.init.Items.dye, 1, 1));
        ItemStack dyed = new immersive_aircraft.item.AircraftDyeRecipe().getCraftingResult(grid);
        check(
            dyed != null && dyed.getDisplayName()
                .equals("Dyed test")
                && immersive_aircraft.backport.Stacks.sub(dyed, "display")
                    .hasKey("color")
                && !immersive_aircraft.backport.Stacks.sub(airship, "display")
                    .hasKey("color"),
            "aircraft dye crafting preserves name and does not mutate input",
            passed);
        AirshipEntity restored = new AirshipEntity(world);
        cleanup.add(restored);
        restored.readItemTag(dyed);
        check(
            restored.getDyeColor() == immersive_aircraft.backport.Stacks.sub(dyed, "display")
                .getInteger("color"),
            "crafted color transfers to aircraft entity",
            passed);
    }

    private static void verifyHitboxes(WorldServer world, List<Entity> cleanup, List<String> passed) {
        BiplaneEntity plane = new BiplaneEntity(world);
        cleanup.add(plane);
        plane.setPosition(32, 220, 32);
        world.theChunkProviderServer.loadChunk(2, 2);
        world.spawnEntityInWorld(plane);
        net.minecraft.util.AxisAlignedBB wing = plane.getAdditionalShapes()
            .get(3);
        double x = (wing.minX + wing.maxX) / 2, y = (wing.minY + wing.maxY) / 2, z = (wing.minZ + wing.maxZ) / 2;
        check(
            !plane.boundingBox.isVecInside(net.minecraft.util.Vec3.createVectorHelper(x, y, z)),
            "wing test is outside central body",
            passed);
        check(plane.distanceToShapesSquared(x, y, z) == 0, "interaction distance includes wing surface", passed);
        net.minecraft.entity.projectile.EntityArrow arrow = new net.minecraft.entity.projectile.EntityArrow(world);
        cleanup.add(arrow);
        arrow.setPosition(x, y, z - 2);
        arrow.motionZ = 3;
        arrow.setDamage(0.1);
        float health = plane.getHealth();
        arrow.onUpdate();
        check(plane.getHealth() < health, "vanilla arrow damages outer wing through active Mixin", passed);
        plane.setHealth(1);
        immersive_aircraft.entity.bullet.BulletEntity bullet = new immersive_aircraft.entity.bullet.BulletEntity(world);
        cleanup.add(bullet);
        bullet.setPosition(x, y, z - 2);
        bullet.motionZ = 3;
        bullet.setDamage(0.1f);
        bullet.onUpdate();
        check(plane.getHealth() < 1 && bullet.isDead, "cannon bullet damages outer wing", passed);
        plane.setHealth(1);
        immersive_aircraft.entity.bullet.BulletEntity own = new immersive_aircraft.entity.bullet.BulletEntity(world);
        cleanup.add(own);
        own.setOwner(plane);
        own.setPosition(x, y, z - 2);
        own.motionZ = 3;
        own.onUpdate();
        check(
            plane.getHealth() == 1 && !own.isDead,
            "own aircraft additional hitboxes excluded from cannon shot",
            passed);
        check(
            new CargoAirshipEntity(world).getInventoryDescription()
                .getRectangles()
                .size() == 4,
            "official cargo inventory boxed panels",
            passed);
    }

    private static void verifyHealth(WorldServer world, EntityPlayerMP player, List<Entity> cleanup,
        List<String> passed) {
        player.mountEntity(null);
        player.setSneaking(false);
        RecordingAirship vehicle = new RecordingAirship(world);
        cleanup.add(vehicle);
        vehicle.setPosition(8, 200, 8);
        check(vehicle.getHealth() == 1, "new aircraft starts at full health", passed);
        check(
            !vehicle.attackEntityFrom(net.minecraft.util.DamageSource.generic, Float.NaN) && vehicle.getHealth() == 1,
            "invalid damage cannot corrupt health",
            passed);
        vehicle.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(player), 1);
        float damaged = vehicle.getHealth();
        check(damaged > 0 && damaged < 1, "damage reduces persistent aircraft health", passed);
        NBTTagCompound saved = new NBTTagCompound();
        vehicle.writeEntityToNBT(saved);
        AirshipEntity restored = new AirshipEntity(world);
        cleanup.add(restored);
        restored.readEntityFromNBT(saved);
        check(restored.getHealth() == damaged, "health survives NBT round trip", passed);
        restored.setPosition(8, 200, 8);
        for (int i = 0; i < 40; i++) tick(restored);
        check(restored.getHealth() == damaged, "wobble recovery does not heal aircraft", passed);
        check(
            vehicle.interactFirst(player) && vehicle.getHealth() > damaged && player.ridingEntity == null,
            "outside interaction repairs before boarding",
            passed);
        boolean shift = immersive_aircraft.config.Config.getInstance().requireShiftForRepair;
        try {
            immersive_aircraft.config.Config.getInstance().requireShiftForRepair = true;
            vehicle.setHealth(0.5f);
            player.setSneaking(true);
            vehicle.interactFirst(player);
            check(
                vehicle.getHealth() > 0.5f && player.openContainer == player.inventoryContainer,
                "shift repair takes priority over opening inventory",
                passed);
        } finally {
            immersive_aircraft.config.Config.getInstance().requireShiftForRepair = shift;
            player.setSneaking(false);
        }
        vehicle.setHealth(Float.NaN);
        check(Float.isFinite(vehicle.getHealth()), "invalid saved health rejected", passed);
        vehicle.setHealth(0.99f);
        vehicle.interactFirst(player);
        check(vehicle.getHealth() == 1, "repair capped at full health", passed);
        vehicle.attackEntityFrom(net.minecraft.util.DamageSource.inFire, 1);
        float fireHealth = vehicle.getHealth();
        check(
            !vehicle.attackEntityFrom(net.minecraft.util.DamageSource.inFire, 1) && vehicle.getHealth() == fireHealth,
            "fire damage cooldown prevents per-tick damage",
            passed);
        for (int i = 0; i < 10; i++) tick(vehicle);
        check(
            vehicle.attackEntityFrom(net.minecraft.util.DamageSource.inFire, 1) && vehicle.getHealth() < fireHealth,
            "fire damage resumes after cooldown",
            passed);
        int cargo = vehicle.getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.INVENTORY)
            .get(0).index;
        int boiler = vehicle.getInventoryDescription()
            .getSlots(VehicleInventoryDescription.SlotType.BOILER)
            .get(0).index;
        vehicle.getInventory()
            .setStack(cargo, new ItemStack(net.minecraft.init.Items.coal, 3));
        vehicle.getInventory()
            .setStack(boiler, new ItemStack(net.minecraft.init.Items.coal, 2));
        vehicle.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(player), 10000);
        check(
            vehicle.isDead && vehicle.getHealth() == 0 && vehicle.drops.size() == 2,
            "lethal player damage drops aircraft and cargo",
            passed);
        check(
            vehicle.getInventory()
                .getStack(cargo) == null
                && vehicle.getInventory()
                    .getStack(boiler) != null,
            "drop policy excludes equipment by default and clears dropped cargo",
            passed);
        RecordingAirship creative = new RecordingAirship(world);
        cleanup.add(creative);
        creative.getInventory()
            .setStack(cargo, new ItemStack(net.minecraft.init.Items.coal));
        boolean wasCreative = player.capabilities.isCreativeMode;
        try {
            player.capabilities.isCreativeMode = true;
            creative.attackEntityFrom(net.minecraft.util.DamageSource.causePlayerDamage(player), 1);
        } finally {
            player.capabilities.isCreativeMode = wasCreative;
        }
        check(
            creative.isDead && creative.drops.size() == 1
                && creative.drops.get(0)
                    .getItem() == net.minecraft.init.Items.coal,
            "creative destruction drops cargo without duplicating aircraft item",
            passed);
    }

    private static final class RecordingAirship extends AirshipEntity {

        final List<ItemStack> drops = new ArrayList<>();

        void fireContact() {
            dealFireDamage(1);
        }

        RecordingAirship(WorldServer world) {
            super(world);
        }

        @Override
        public net.minecraft.entity.item.EntityItem entityDropItem(ItemStack stack, float offset) {
            drops.add(stack.copy());
            return null; // Test recorder: no dropped entities left in the test world.
        }
    }

    private static void tick(Entity entity) {
        // World advances this counter before invoking Entity.onUpdate in 1.7.10.
        ++entity.ticksExisted;
        entity.onUpdate();
    }

    private static void attachFakeConnection(EntityPlayerMP player) {
        player.playerNetServerHandler = new net.minecraft.network.NetHandlerPlayServer(
            MinecraftServer.getServer(),
            new net.minecraft.network.NetworkManager(false),
            player) {

            @Override
            public void sendPacket(net.minecraft.network.Packet packet) { /* Test-only packet sink. */ }
        };
    }

    private static void check(boolean condition, String name, List<String> passed) {
        if (!condition) throw new AssertionError(name);
        passed.add(name);
    }
}
