package ia.independent.server;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import java.io.File;
import java.util.*;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.*;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.*;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.*;
import net.minecraft.world.*;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.ForgeChunkManager;
import ia.independent.server.BackendAdapter.Aircraft;
import ia.independent.server.BackendAdapter.Control;

/** Sequential main-thread state machines. Never calls entity.onUpdate/updateController. */
public final class SuiteRunner {
    private static final String OFFICIAL="7690eb782e8ca3d652a628c8ef74018722f64b0e";
    private static final double EPS=1.0e-4;
    private static final int WINDOW=12, WARMUP=4, ACTION_WAIT=3, CHUNK_RADIUS=3;
    private BackendAdapter backend;
    private WorldServer world;
    private AutoCloseable lease;
    private ICommandSender sender;
    private final Deque<Scenario> queue=new ArrayDeque<Scenario>();
    private final List<Map<String,Object>> results=new ArrayList<Map<String,Object>>();
    private Scenario current;
    private Context context;
    private boolean running;
    private String state="idle", runId;
    private File reportFile;
    private long elapsedTicks, startMillis;
    private int dimension;
    private final List<int[]> platformBlocks=new ArrayList<int[]>();
    private final List<ForgeChunkManager.Ticket> chunkTickets=new ArrayList<ForgeChunkManager.Ticket>();
    private final List<ChunkCoordIntPair> leasedChunks=new ArrayList<ChunkCoordIntPair>();
    private static boolean registered;
    private static int registeredDimension;

    public boolean isRunning() {return running;}
    public String status() {return state+(current==null?"":"; case="+current.id)+"; remaining="+queue.size()+"; report="+reportFile;}
    public void begin(BackendAdapter adapter,String selected,ICommandSender issuer) throws Exception {
        if(running)throw new IllegalStateException("another independent test session is active");
        List<Aircraft> models=new ArrayList<Aircraft>();
        for(Aircraft a:Aircraft.values())if("all".equals(selected)||a.id.equals(selected))models.add(a);
        if(models.isEmpty())throw new IllegalArgumentException("unknown aircraft "+selected);
        backend=adapter;sender=issuer;results.clear();queue.clear();context=null;current=null;
        for(Aircraft a:models) {
            queue.add(new Motion(a,"horizontal",a==Aircraft.QUADROCOPTER?"dx":"yaw",Control.LEFT,Control.RIGHT,a==Aircraft.QUADROCOPTER?1:-1));
            queue.add(new Motion(a,"forward",a.fixedWing()||a==Aircraft.GYRODYNE?"pitch":"dz",Control.FORWARD,Control.BACKWARD,1));
            if(!a.fixedWing())queue.add(new Motion(a,"vertical","dy",Control.UP,Control.DOWN,1));
            queue.add(new Cold(a));queue.add(new Permission(a));queue.add(new Boarding(a));
            queue.add(new Dismount(a,"nonrider"));queue.add(new Dismount(a,"pilot"));
            if(a.seats>1)queue.add(new Dismount(a,"passenger"));
            queue.add(new Seat(a));queue.add(new Cargo(a));queue.add(new Save(a));
            queue.add(new UnsupportedClient(a));
        }
        runId=Long.toString(System.currentTimeMillis())+"-"+Long.toHexString(System.nanoTime());
        reportFile=new File(new File(System.getProperty("user.dir"),"ia-independent-results"),runId+".json");
        platformBlocks.clear();elapsedTicks=0;startMillis=System.currentTimeMillis();running=true;state="queued";
        writeReport();
    }
    public void cancel(String reason) {
        if(!running)return;
        if(current!=null) {current.result.put("status","CANCELLED");current.result.put("reason",reason);results.add(current.result);current=null;}
        while(!queue.isEmpty()) {Scenario s=queue.remove();s.result.put("status","NOT_RUN");s.result.put("reason",reason);results.add(s.result);}
        finish("cancelled: "+reason);
    }
    @SubscribeEvent public void onTick(TickEvent.ServerTickEvent event) {
        if(!running)return;
        try {
            if(event.phase==TickEvent.Phase.START) {
                if(world==null)openWorld();
                verifyChunkLease();
                if(current==null) {
                    if(queue.isEmpty()) {finish("complete");return;}
                    current=queue.remove();context=new Context();
                    current.result.put("start_server_tick",elapsedTicks);
                    state="running";current.start(context);
                }
                context.guard();current.before(context);
            } else {
                elapsedTicks++;
                verifyChunkLease();
                if(current==null)return;
                current.after(context);
                if(current.done)record("PASS",null);
                if(elapsedTicks>12000)throw new IllegalStateException("suite exceeded 12000 natural server ticks");
            }
        } catch(BackendAdapter.Unsupported e) {record("UNSUPPORTED",e);}
          catch(AssertionError e) {record("FAIL",e);}
          catch(Throwable e) {record("ERROR",e);}
    }
    private void openWorld() throws Exception {
        dimension=Integer.getInteger("ia.independent.dimension",28194).intValue();
        if(!registered) {
            if(DimensionManager.isDimensionRegistered(dimension))throw new IllegalStateException("test dimension id already registered: "+dimension);
            if(!DimensionManager.registerProviderType(dimension,TestWorldProvider.class,true))throw new IllegalStateException("provider id already registered: "+dimension);
            DimensionManager.registerDimension(dimension,dimension);registered=true;registeredDimension=dimension;
        } else if(dimension!=registeredDimension)throw new IllegalStateException("dimension property changed during server lifetime");
        if(DimensionManager.getWorld(dimension)!=null)throw new FixtureException("test dimension still loaded; wait for its pending unload before another session");
        DimensionManager.initDimension(dimension);world=DimensionManager.getWorld(dimension);
        if(world==null||!(world.provider instanceof TestWorldProvider))throw new IllegalStateException("isolated world unavailable");
        world.setAllowedSpawnTypes(false,false);
        acquireChunkLease();
        for(Object raw:new ArrayList<Object>(world.loadedEntityList)) {
            Entity e=(Entity)raw;
            if(!e.isDead)throw new IllegalStateException("isolated dimension contains pre-existing entity; refusing to remove it: "+e.getClass().getName());
        }
        for(int x=-16;x<=16;x++)for(int z=-16;z<=16;z++) {
            if(world.getBlock(x,63,z)!=Blocks.air)throw new IllegalStateException("test platform area is not empty; no overwrite");
        }
        for(int x=-16;x<=16;x++)for(int z=-16;z<=16;z++) {
            fixture(world.setBlock(x,63,z,Blocks.bedrock,0,2),"cannot place test platform");
            platformBlocks.add(new int[]{x,63,z});
        }
        lease=backend.beginSession(world);
        if(lease==null)throw new IllegalStateException("adapter must return restoring session lease");
    }
    private void record(String verdict,Throwable failure) {
        if(current==null) {
            results.add(Json.map("id","session_setup_or_fixture","status",verdict,"reason",describe(failure)));
            while(!queue.isEmpty()) {Scenario pending=queue.remove();pending.result.put("status","NOT_RUN");pending.result.put("reason","session fixture unavailable");results.add(pending.result);}
            finish("session error: "+describe(failure));return;
        }
        current.result.put("status",verdict);
        current.result.put("end_server_tick",elapsedTicks);
        if(failure!=null)current.result.put("reason",describe(failure));
        if(context!=null) {
            try {context.close();}catch(Throwable e) {current.result.put("cleanup_error",describe(e));current.result.put("status","ERROR");}
        }
        results.add(current.result);current=null;context=null;
        try {writeReport();}catch(Exception e) {finish("report error: "+describe(e));}
    }
    private void finish(String why) {
        List<String> cleanupErrors=new ArrayList<String>();
        if(context!=null)try {context.close();}catch(Throwable e) {cleanupErrors.add(describe(e));}
        context=null;
        if(lease!=null)try {lease.close();}catch(Throwable e) {cleanupErrors.add("config restore: "+describe(e));}
        lease=null;
        if(world!=null) {
            try {
                for(int[] p:platformBlocks)if(world.getBlock(p[0],p[1],p[2])==Blocks.bedrock)world.setBlockToAir(p[0],p[1],p[2]);
                platformBlocks.clear();
            } catch(Throwable e) {cleanupErrors.add("platform cleanup: "+describe(e));}
        }
        // Release even if entity/config/platform cleanup failed. No orphan chunk lease.
        for(ForgeChunkManager.Ticket ticket:chunkTickets)try {ForgeChunkManager.releaseTicket(ticket);}catch(Throwable e) {cleanupErrors.add("ticket release: "+describe(e));}
        chunkTickets.clear();leasedChunks.clear();
        if(world!=null) {
            try {
                for(int x=-CHUNK_RADIUS;x<=CHUNK_RADIUS;x++)for(int z=-CHUNK_RADIUS;z<=CHUNK_RADIUS;z++)world.theChunkProviderServer.unloadChunksIfNotNearSpawn(x,z);
                DimensionManager.unloadWorld(dimension);
            }catch(Throwable e) {cleanupErrors.add("world cleanup: "+describe(e));}
        }
        world=null;running=false;state=why;
        if(!cleanupErrors.isEmpty()) {results.add(Json.map("id","session_cleanup","status","ERROR","errors",cleanupErrors));state="cleanup error";}
        try {writeReport();}catch(Throwable e) {state="report write failed: "+describe(e);}
        if(sender!=null)sender.addChatMessage(new ChatComponentText("Independent aircraft tests: "+state+"; JSON "+reportFile));
    }
    private void writeReport() throws Exception {
        Map<String,Integer> counts=new LinkedHashMap<String,Integer>();
        for(Map<String,Object> r:results) {String key=String.valueOf(r.get("status"));counts.put(key,counts.containsKey(key)?counts.get(key)+1:1);}
        Map<String,Object> report=Json.map("schema",1,"suite","independent-server-v1.1-fixture","adapter_abi",BackendAdapter.ABI,"official_commit",OFFICIAL,
            "run_id",runId,"state",state,"running",running,"elapsed_natural_server_ticks",elapsedTicks,"elapsed_wall_ms",System.currentTimeMillis()-startMillis,
            "dimension",dimension,"chunk_radius",CHUNK_RADIUS,"active_forced_chunks",leasedChunks.size(),"active_chunk_tickets",chunkTickets.size(),"fixture_actor","Forge FakePlayer with packet sink; no real client", "adapter_identity",backend.identity(),
            "counts",counts,"results",results,"scope","Server state, target server-physics contract, container logic and native NBT. No client keyboard, real window, packet transport or visual validation.");
        Json.write(reportFile,report);
    }
    private static final class FixtureException extends Exception {
        FixtureException(String why) {super(why);}
    }
    private static void fixture(boolean ok,String why) throws FixtureException {
        if(!ok)throw new FixtureException(why);
    }
    private void acquireChunkLease() throws Exception {
        fixture(IndependentAircraftTests.ticketOwner()!=null,"test Mod chunk-ticket owner unavailable");
        ForgeChunkManager.Ticket active=null;
        int remainingCapacity=0;
        for(int x=-CHUNK_RADIUS;x<=CHUNK_RADIUS;x++)for(int z=-CHUNK_RADIUS;z<=CHUNK_RADIUS;z++) {
            if(active==null||remainingCapacity==0) {
                active=ForgeChunkManager.requestTicket(IndependentAircraftTests.ticketOwner(),world,ForgeChunkManager.Type.NORMAL);
                fixture(active!=null,"Forge chunk-ticket allocation refused; configure enough tickets for exactly 49 test chunks");
                chunkTickets.add(active);active.getModData().setString("ia_independent_run",runId);
                int depth=active.getChunkListDepth();remainingCapacity=depth<=0?49:depth;
            }
            ChunkCoordIntPair pair=new ChunkCoordIntPair(x,z);
            ForgeChunkManager.forceChunk(active,pair);
            fixture(active.getChunkList().contains(pair),"Forge did not retain forced test chunk "+x+","+z);
            leasedChunks.add(pair);remainingCapacity--;
            world.theChunkProviderServer.loadChunk(x,z);
        }
        verifyChunkLease();
    }
    private void verifyChunkLease() throws FixtureException {
        if(world==null)return;
        fixture(DimensionManager.getWorld(dimension)==world,"isolated WorldServer unloaded or replaced during session");
        fixture(leasedChunks.size()==49,"test arena chunk lease is incomplete");
        for(ChunkCoordIntPair pair:leasedChunks) {
            fixture(world.getPersistentChunks().containsKey(pair),"test chunk lost Forge ticket: "+pair.chunkXPos+","+pair.chunkZPos);
            fixture(world.theChunkProviderServer.chunkExists(pair.chunkXPos,pair.chunkZPos),"forced test chunk is not loaded: "+pair.chunkXPos+","+pair.chunkZPos);
        }
    }
    private static String describe(Throwable e) {return e==null?"unknown":e.getClass().getName()+": "+e.getMessage();}
    private static void require(boolean ok,String why) {if(!ok)throw new AssertionError(why);}
    private static void finite(double n,String what) {require(!Double.isNaN(n)&&!Double.isInfinite(n),"non-finite "+what);}
    private static int cargoIndex(Aircraft a) {
        switch(a) {case AIRSHIP:case CARGO_AIRSHIP:return 7;case BIPLANE:case BAMBOO_HOPPER:return 8;case GYRODYNE:return 4;case QUADROCOPTER:return 3;case WARSHIP:return 13;default:throw new AssertionError();}
    }
    private static List<Double> vec(double x,double y,double z) {return Arrays.asList(x,y,z);}
    private static Map<String,Object> snapshot(Entity e) {
        return Json.map("entity_id",e.getEntityId(),"class",e.getClass().getName(),"position",vec(e.posX,e.posY,e.posZ),"motion",vec(e.motionX,e.motionY,e.motionZ),
            "yaw",e.rotationYaw,"pitch",e.rotationPitch,"ticks_existed",e.ticksExisted,"on_ground",e.onGround,"dead",e.isDead,
            "riding_entity",e.ridingEntity==null?null:e.ridingEntity.getEntityId(),"ridden_by_entity",e.riddenByEntity==null?null:e.riddenByEntity.getEntityId());
    }
    private final class Context implements AutoCloseable {
        Entity plane;
        Aircraft model;
        final List<TestPlayer> players=new ArrayList<TestPlayer>();
        final Set<Entity> owned=Collections.newSetFromMap(new IdentityHashMap<Entity,Boolean>());
        final List<Container> containers=new ArrayList<Container>();
        void spawn(Aircraft a,boolean air,boolean power,int numberOfPlayers,boolean mountPilot) throws Exception {
            fixture(plane==null,"fixture already active");verifyChunkLease();model=a;
            plane=backend.createAircraft(world,a);
            fixture(plane!=null&&plane.worldObj==world&&!plane.isDead,"factory must return actual live entity in test world");
            fixture(!world.loadedEntityList.contains(plane),"factory returned a pre-spawned entity");
            plane.setLocationAndAngles(0.5,air?160:64,0.5,0,0);
            plane.motionX=plane.motionY=plane.motionZ=0;plane.onGround=!air;plane.ticksExisted=100;
            fixture(world.spawnEntityInWorld(plane),"aircraft spawn rejected despite chunk lease (possible EntityJoinWorldEvent cancellation)");owned.add(plane);
            for(int i=0;i<numberOfPlayers;i++) {
                TestPlayer p=new TestPlayer(world,"[IAOracle"+i+"]");
                p.setLocationAndAngles(2.5+i*0.25,air?160:64,0.5,0,0);
                p.rotationYawHead=0;p.ticksExisted=100;
                fixture(world.spawnEntityInWorld(p),"FakePlayer spawn rejected");players.add(p);owned.add(p);
            }
            if(mountPilot)interact(0);
            backend.prepareFixture(plane,power); // Exactly once for this entity, before its observation window.
        }
        void interact(int actor) {TestPlayer p=players.get(actor);p.setSneaking(false);p.interactWith(plane);}
        Entity seat(int index) throws Exception {
            Entity anchor=backend.seatEntity(plane,index);
            if(anchor!=null) {
                fixture(anchor.worldObj==world&&!anchor.isDead,"seat binding did not return a live native entity in test world");
                fixture(world.getEntityByID(anchor.getEntityId())==anchor,"seat binding returned an entity not registered in the real world");
                owned.add(anchor);
            }
            return anchor;
        }
        void assertSeats(int[] actorAtSeat) throws Exception {
            Set<Entity> anchors=Collections.newSetFromMap(new IdentityHashMap<Entity,Boolean>());
            Set<Integer> mounted=new HashSet<Integer>();
            for(int seat=0;seat<actorAtSeat.length;seat++) {
                int actor=actorAtSeat[seat];Entity anchor=seat(seat);
                if(actor<0) {if(anchor!=null)require(anchor.riddenByEntity==null,"empty logical seat has a native rider");continue;}
                require(anchor!=null,"occupied seat has no native entity: "+seat);
                require(anchors.add(anchor),"two occupied logical seats alias one native entity");
                TestPlayer p=players.get(actor);
                require(p.ridingEntity==anchor,"actor "+actor+" does not natively ride seat "+seat);
                require(anchor.riddenByEntity==p,"seat "+seat+" lacks native back-reference to actor "+actor);
                require(mounted.add(actor),"same actor occupies two logical seats");
            }
            for(int i=0;i<players.size();i++)if(!mounted.contains(i))require(players.get(i).ridingEntity==null,"unassigned actor is still mounted: "+i);
        }
        void capture(Scenario s,String label,int localTick) throws Exception {
            List<Object> ps=new ArrayList<Object>();for(TestPlayer p:players) {Map<String,Object> observed=snapshot(p);observed.put("attempted_outgoing_packet_classes",new ArrayList<String>(p.outgoingPackets));ps.add(observed);}
            s.samples.add(Json.map("label",label,"local_tick",localTick,"server_tick",elapsedTicks,"world_time",world.getTotalWorldTime(),"phase","END","plane",snapshot(plane),"players",ps));
            for(double n:new double[]{plane.posX,plane.posY,plane.posZ,plane.motionX,plane.motionY,plane.motionZ,plane.rotationYaw,plane.rotationPitch})finite(n,"entity observation");
            require(!plane.isDead,"aircraft died during fixture");
            require(Math.abs(plane.posX)<40&&Math.abs(plane.posZ)<40&&plane.posY>32&&plane.posY<240,"aircraft left bounded test arena");
        }
        void guard() throws Exception {
            if(plane!=null&&!plane.isDead)for(int i=0;i<model.seats;i++) {
                try {seat(i);}catch(BackendAdapter.Unsupported e) { /* occupied seats are checked by scenarios */ }
            }
            for(Object raw:new ArrayList<Object>(world.loadedEntityList)) {
                Entity e=(Entity)raw;if(e.isDead)continue;
                fixture(owned.contains(e),"external/unbound entity interference; refusing to delete it: "+e.getClass().getName()+" #"+e.getEntityId());
            }
        }
        public void close() throws Exception {
            List<Throwable> failures=new ArrayList<Throwable>();
            for(TestPlayer p:players)p.inventory.setItemStack(null); // Cleanup only, after all assertion samples; prevents a failing test dropping its cursor into the world.
            for(Container c:containers)try {if(!players.isEmpty())c.onContainerClosed(players.get(0));}catch(Throwable e) {failures.add(e);}
            containers.clear();
            for(TestPlayer p:players)try {if(p.ridingEntity!=null)p.mountEntity(null);}catch(Throwable e) {failures.add(e);}
            // Gather real seat entities before destroying their parent. No blanket world deletion.
            if(plane!=null&&!plane.isDead)for(int i=0;i<model.seats;i++)try {seat(i);}catch(Throwable ignored) { }
            for(Entity e:new ArrayList<Entity>(owned))try {e.setDead();world.removeEntity(e);}catch(Throwable t) {failures.add(t);}
            for(TestPlayer p:players)try {p.closeNetwork();}catch(Throwable e) {failures.add(e);}
            players.clear();owned.clear();plane=null;
            if(!failures.isEmpty())throw new IllegalStateException("fixture cleanup failed: "+describe(failures.get(0)));
        }
    }
    private abstract static class Scenario {
        final Aircraft model;final String id;final Map<String,Object> result;
        final List<Object> samples=new ArrayList<Object>(), checks=new ArrayList<Object>();
        boolean done;int tick;
        Scenario(Aircraft a,String suffix,String scope,String... sources) {
            model=a;id=a.id+"."+suffix;
            result=Json.map("id",id,"model",a.id,"scope",scope,"sources",Arrays.asList(sources),"samples",samples,"assertions",checks);
        }
        abstract void start(Context c) throws Exception;
        abstract void before(Context c) throws Exception;
        abstract void after(Context c) throws Exception;
        void check(boolean condition,String property,Object observed,Object expected) {
            checks.add(Json.map("property",property,"observed",observed,"expected",expected,"passed",condition));
            require(condition,property+"; observed="+observed+"; expected="+expected);
        }
        void eq(int actual,int expected,String property) {check(actual==expected,property,actual,expected);}
    }
    private final class Motion extends Scenario {
        final String metric;final Control positive,negative;final int sign;
        int trial;
        Frame first;
        final double[] values=new double[3];
        Motion(Aircraft a,String suffix,String metric,Control positive,Control negative,int sign) {
            super(a,"motion_"+suffix,"TARGET_SERVER_PHYSICS_CONTRACT",
                "official/common/src/main/java/immersive_aircraft/entity/AircraftEntity.java:130-138",
                "official/common/src/main/java/immersive_aircraft/entity/QuadrocopterEntity.java:41-78",
                "official/common/src/main/java/immersive_aircraft/entity/AirshipEntity.java:42-58",
                "official/common/src/main/java/immersive_aircraft/entity/GyrodyneEntity.java:61-96");
            this.metric=metric;this.positive=positive;this.negative=negative;this.sign=sign;
            result.put("window_natural_ticks",WINDOW);result.put("warmup_ticks",WARMUP);
            result.put("window_basis","12 ticks is a short qualitative response window, not an exact upstream trajectory. Identical fresh fixtures; signed changes bracket a neutral baseline; epsilon=1e-4 block or degree.");
        }
        void start(Context c) throws Exception {c.spawn(model,true,true,1,true);}
        void before(Context c) throws Exception {
            if(c.plane==null)c.spawn(model,true,true,1,true);
            backend.submitControl(c.players.get(0),c.plane,tick<WARMUP||trial==0?Control.NONE:trial==1?positive:negative);
        }
        void after(Context c) throws Exception {
            c.capture(this,"trial_"+trial,tick);
            if(tick==WARMUP-1) {c.assertSeats(new int[]{0});first=new Frame(c.plane);}
            if(tick==WARMUP+WINDOW-1) {
                Frame end=new Frame(c.plane);
                check(end.age-first.age>=WINDOW,"native entity advanced naturally",end.age-first.age,">="+WINDOW);
                values[trial]=end.change(first,metric);
                result.put("neutral_positive_negative",Arrays.asList(values[0],values[1],values[2]));
                if(trial==2) {
                    check(sign*(values[1]-values[0])>EPS,"positive action has signed external "+metric,values[1]-values[0],sign+" * delta > "+EPS);
                    check(sign*(values[0]-values[2])>EPS,"reverse action has reverse external "+metric,values[2]-values[0],-sign+" * delta > "+EPS);
                    done=true;
                } else {c.close();trial++;tick=-1;}
            }
            tick++;
        }
    }
    private static final class Frame {
        final double x,y,z,yaw,pitch;final int age;
        Frame(Entity e) {x=e.posX;y=e.posY;z=e.posZ;yaw=e.rotationYaw;pitch=e.rotationPitch;age=e.ticksExisted;}
        double change(Frame start,String metric) {
            if("dx".equals(metric))return x-start.x;
            if("dy".equals(metric))return y-start.y;
            if("dz".equals(metric))return z-start.z;
            if("yaw".equals(metric))return MathHelper.wrapAngleTo180_float((float)(yaw-start.yaw));
            if("pitch".equals(metric))return MathHelper.wrapAngleTo180_float((float)(pitch-start.pitch));
            throw new IllegalArgumentException(metric);
        }
    }
    private final class Permission extends Scenario {
        int trial;Frame first;final double[][] values=new double[2][];
        Permission(Aircraft a) {
            super(a,"nonpilot_control","TARGET_SERVER_PHYSICS_PERMISSION",
                "official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:720-739,1052-1063",
                "official/common/src/main/java/immersive_aircraft/network/c2s/PilotInputMessage.java:44-47");
        }
        void start(Context c) throws Exception {spawn(c);}
        private void spawn(Context c) throws Exception {c.spawn(model,true,true,2,true);if(model.seats>1)c.interact(1);}
        void before(Context c) throws Exception {
            if(c.plane==null)spawn(c);
            backend.submitControl(c.players.get(0),c.plane,Control.NONE);
            if(trial==1&&tick>=WARMUP)backend.submitControl(c.players.get(1),c.plane,Control.LEFT);
        }
        void after(Context c) throws Exception {
            c.capture(this,"permission_trial_"+trial,tick);
            if(tick==WARMUP-1) {int[] seats=new int[model.seats];Arrays.fill(seats,-1);seats[0]=0;if(model.seats>1)seats[1]=1;c.assertSeats(seats);first=new Frame(c.plane);}
            if(tick==WARMUP+WINDOW-1) {
                Frame end=new Frame(c.plane);values[trial]=new double[]{end.change(first,"dx"),end.change(first,"dy"),end.change(first,"dz"),end.change(first,"yaw"),end.change(first,"pitch")};
                check(end.age-first.age>=WINDOW,"native entity advanced naturally",end.age-first.age,">="+WINDOW);
                if(trial==1) {
                    for(int i=0;i<values[0].length;i++)check(Math.abs(values[1][i]-values[0][i])<=EPS,"nonpilot did not change external motion component "+i,values[1][i]-values[0][i],"abs <= "+EPS);
                    done=true;
                } else {c.close();trial++;tick=-1;}
            }
            tick++;
        }
    }
    /** One capability per scenario: an optional seat-change handler cannot hide basic dismount results. */
    private final class Boarding extends Scenario {
        int[] seats;
        Boarding(Aircraft a) {super(a,"mount_capacity","SERVER_NATIVE_RIDING_RELATIONSHIPS",
            "official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:238-255,298-305,951-952,1000-1020");}
        void start(Context c) throws Exception {c.spawn(model,false,false,model.seats+1,false);seats=new int[model.seats];Arrays.fill(seats,-1);}
        void before(Context c) throws Exception {
            if(tick%(ACTION_WAIT+1)==0) {
                int actor=tick/(ACTION_WAIT+1);
                if(actor<=model.seats) {c.interact(actor);if(actor<model.seats)seats[actor]=actor;}
            }
        }
        void after(Context c) throws Exception {
            c.capture(this,"mount_capacity",tick);
            if(tick%(ACTION_WAIT+1)==ACTION_WAIT) {
                c.assertSeats(seats);checks.add(Json.map("property","capacity and native seat back-references","tick",tick,"expected_actor_at_seat",toList(seats),"passed",true));
                if(tick/(ACTION_WAIT+1)>=model.seats)done=true;
            }
            tick++;
        }
    }
    private final class Dismount extends Scenario {
        final String who;int[] seats;int actor;
        Dismount(Aircraft a,String who) {
            super(a,who+"_dismount","SERVER_DISMOUNT_COMMAND",
                "official/common/src/main/java/immersive_aircraft/network/c2s/CommandMessage.java:47-56",
                "official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:259-272,1014-1020");
            this.who=who;
        }
        void start(Context c) throws Exception {
            boolean secondRider=model.seats>1&&!"nonrider".equals(who);
            int actors=secondRider||"nonrider".equals(who)?2:1;
            c.spawn(model,false,false,actors,true);if(secondRider)c.interact(1);
            seats=new int[model.seats];Arrays.fill(seats,-1);seats[0]=0;if(secondRider)seats[1]=1;
            actor="pilot".equals(who)?0:1;
        }
        void before(Context c) throws Exception {
            if(tick==ACTION_WAIT+1)backend.requestDismount(c.players.get(actor),c.plane);
        }
        void after(Context c) throws Exception {
            c.capture(this,who+"_dismount",tick);
            if(tick==ACTION_WAIT)c.assertSeats(seats);
            if(tick==2*ACTION_WAIT+1) {
                if("pilot".equals(who))seats[0]=-1;
                else if("passenger".equals(who))seats[1]=-1;
                c.assertSeats(seats);checks.add(Json.map("property",who+" dismount after bounded natural queue wait","expected_actor_at_seat",toList(seats),"wait_ticks",ACTION_WAIT,"passed",true));done=true;
            }
            tick++;
        }
    }
    private final class Seat extends Scenario {
        int[] seats;
        Seat(Aircraft a) {super(a,"seat_request_permissions","SERVER_OPTIONAL_SEAT_CHANGE",
            "official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:213-235",
            "official/common/src/main/java/immersive_aircraft/network/c2s/SeatChangeMessage.java:39-42");}
        void start(Context c) throws Exception {
            c.spawn(model,false,false,model.seats>1?3:2,true);if(model.seats>1)c.interact(1);
            seats=new int[model.seats];Arrays.fill(seats,-1);seats[0]=0;if(model.seats>1)seats[1]=1;
        }
        void before(Context c) throws Exception {
            if(tick==4&&model.seats>1)backend.requestSeat(c.players.get(1),c.plane,0);
            if(tick==8)backend.requestSeat(c.players.get(model.seats>1?1:0),c.plane,-1);
            if(tick==12)backend.requestSeat(c.players.get(model.seats>1?1:0),c.plane,model.seats);
            if(tick==16)backend.requestSeat(c.players.get(model.seats>1?2:1),c.plane,0);
        }
        void after(Context c) throws Exception {
            c.capture(this,"optional_seat_change",tick);
            if(tick==3)c.assertSeats(seats);
            if(tick==7&&model.seats>1) {seats[0]=1;seats[1]=0;c.assertSeats(seats);}
            if(tick==11||tick==15||tick==19) {
                c.assertSeats(seats);checks.add(Json.map("property","seat permissions and range after natural queue wait","tick",tick,"expected_actor_at_seat",toList(seats),"passed",true));
            }
            if(tick>=19)done=true;tick++;
        }
    }
    private final class Cold extends Scenario {
        int trial;Frame first;
        Cold(Aircraft a) {super(a,"cold_boarding_no_input","SERVER_COLD_NO_INPUT_PROPERTY",
            "official/common/src/main/java/immersive_aircraft/entity/EngineVehicle.java:119-121",
            "official/common/src/main/java/immersive_aircraft/entity/AirplaneEntity.java:68-105",
            "official/common/src/main/java/immersive_aircraft/entity/AirshipEntity.java:49-58",
            "official/common/src/main/java/immersive_aircraft/entity/GyrodyneEntity.java:61-96",
            "official/common/src/main/java/immersive_aircraft/entity/QuadrocopterEntity.java:70-78");
            result.put("window_basis","20 natural ground ticks. With zero initial horizontal motion, no directional input and no wind/collision forcing, propulsion terms multiplied by directional input must not create horizontal acceleration. Engines may auto-start on rotorcraft; no internal engine assertion.");
        }
        void start(Context c) throws Exception {spawn(c);}
        void spawn(Context c) throws Exception {c.spawn(model,false,false,1,true);first=new Frame(c.plane);}
        void before(Context c) throws Exception {
            if(c.plane==null)spawn(c);
            if(trial==1)backend.submitControl(c.players.get(0),c.plane,Control.NONE);
        }
        void after(Context c) throws Exception {
            c.capture(this,trial==0?"no_control_messages":"NONE_control_stream",tick);
            if(tick==ACTION_WAIT)c.assertSeats(new int[]{0});
            double horizontal=Math.hypot(c.plane.posX-first.x,c.plane.posZ-first.z);
            double speed=Math.hypot(c.plane.motionX,c.plane.motionZ);
            check(horizontal<=EPS,"cold ground no-input horizontal displacement",horizontal,"<= "+EPS);
            check(speed<=EPS,"cold ground no-input horizontal speed",speed,"<= "+EPS);
            if(tick==19) {
                check(c.plane.ticksExisted-first.age>=20,"cold fixture advanced naturally",c.plane.ticksExisted-first.age,">=20");
                if(trial==1)done=true;else {c.close();trial++;tick=-1;}
            }
            tick++;
        }
    }
    private static List<Integer> toList(int[] values) {List<Integer> result=new ArrayList<Integer>();for(int v:values)result.add(v);return result;}
    private final class Cargo extends Scenario {
        IInventory inv;Container menu;int cargoMenu,playerMenu;
        Cargo(Aircraft a) {super(a,"container_transfer_conservation","CONTAINER_LOGIC_ONLY",
            "official/common/src/main/java/immersive_aircraft/screen/VehicleScreenHandler.java:25-42,49-121",
            "official/common/src/main/resources/data/immersive_aircraft/aircraft/"+a.id+".json:inventorySlots");}
        void start(Context c) throws Exception {
            c.spawn(model,false,false,1,false);inv=backend.inventory(c.plane);
            fixture(inv!=null,"no actual IInventory binding");eq(inv.getSizeInventory(),model.totalSlots,"official vehicle slot count");
            for(int i=0;i<inv.getSizeInventory();i++)fixture(inv.getStackInSlot(i)==null,"fixture inventory is not empty");
            inv.setInventorySlotContents(cargoIndex(model),new ItemStack(Blocks.stone,60));
            c.players.get(0).inventory.setInventorySlotContents(0,new ItemStack(Blocks.stone,10));
            c.players.get(0).inventory.setItemStack(new ItemStack(Blocks.stone,5));
            menu=backend.createContainer(c.players.get(0),c.plane);
            fixture(menu!=null,"production container binding unavailable");c.containers.add(menu);
            eq(menu.inventorySlots.size(),model.totalSlots+36,"container vehicle plus player slots");
            cargoMenu=findSlot(menu,inv,cargoIndex(model));playerMenu=findSlot(menu,c.players.get(0).inventory,0);
            fixture(cargoMenu>=0&&playerMenu>=0,"container not bound to the real inventories");
            eq(totalStone(c.players.get(0),inv),75,"initial inventory/cursor conservation total");
        }
        void before(Context c) throws Exception {
            TestPlayer p=c.players.get(0);
            if(tick==1)menu.transferStackInSlot(p,playerMenu);
            if(tick==3)menu.transferStackInSlot(p,cargoMenu);
            if(tick==5||tick==7||tick==9)menu.slotClick(cargoMenu,0,0,p);
        }
        void after(Context c) throws Exception {
            c.capture(this,"container_logic",tick);TestPlayer p=c.players.get(0);
            samples.add(Json.map("container_tick",tick,"vehicle_stone",stone(inv),"player_stone",stone(p.inventory),"cursor_stone",stone(p.inventory.getItemStack()),"vehicle_inventory",inventorySnapshot(inv)));
            eq(totalStone(p,inv),75,"stone count conserved including cursor at tick "+tick);
            if(tick==2) {eq(stone(inv.getStackInSlot(cargoIndex(model))),64,"quick move merges to 64");eq(stone(inv),70,"player -> aircraft quick move");eq(stone(p.inventory),0,"player source consumed");}
            if(tick==4) {eq(stone(inv),6,"aircraft -> player quick move remainder");eq(stone(p.inventory),64,"reverse quick move result");}
            if(tick==6) {eq(stone(inv.getStackInSlot(cargoIndex(model))),5,"ordinary click deposits cursor");eq(stone(p.inventory.getItemStack()),0,"cursor cleared after deposit");}
            if(tick==8) {eq(stone(inv.getStackInSlot(cargoIndex(model))),0,"ordinary click withdraws stack");eq(stone(p.inventory.getItemStack()),5,"cursor receives withdrawn stack");}
            if(tick>=10) {eq(stone(p.inventory.getItemStack()),0,"cursor empty before close");done=true;}tick++;
        }
    }
    private final class Save extends Scenario {
        NBTTagCompound tag;IInventory inv;ItemStack expected;Entity original;
        Save(Aircraft a) {super(a,"native_nbt_roundtrip","SERVER_ENTITY_NBT_LOGIC",
            "official/common/src/main/java/immersive_aircraft/entity/InventoryVehicleEntity.java:175-187",
            "official/common/src/main/java/immersive_aircraft/entity/inventory/SparseSimpleInventory.java:27-52");}
        void start(Context c) throws Exception {
            c.spawn(model,false,false,1,false);inv=backend.inventory(c.plane);original=c.plane;
            expected=new ItemStack(Blocks.stone,23,0);NBTTagCompound marker=new NBTTagCompound();marker.setString("ia_independent_marker","slot-preservation-v1");expected.setTagCompound(marker);
            inv.setInventorySlotContents(cargoIndex(model),expected.copy());
        }
        void before(Context c) throws Exception {
            if(tick==1) {
                tag=new NBTTagCompound();check(c.plane.writeToNBTOptional(tag),"native entity can serialize with registry id",tag.getString("id"),"nonempty registered id");
                original.setDead();world.removeEntity(original);
            }
            if(tick==3) {
                Entity reloaded=EntityList.createEntityFromNBT((NBTTagCompound)tag.copy(),world);
                require(reloaded!=null,"EntityList.createEntityFromNBT returned null");
                require(reloaded!=original&&reloaded.getClass()==original.getClass(),"NBT did not recreate the production registered class");
                fixture(world.spawnEntityInWorld(reloaded),"reloaded entity spawn rejected");
                c.plane=reloaded;c.owned.add(reloaded);inv=backend.inventory(reloaded);
            }
        }
        void after(Context c) throws Exception {
            if(tick!=1&&tick!=2)c.capture(this,"native_nbt",tick);
            if(tick==4) {
                eq(inv.getSizeInventory(),model.totalSlots,"NBT preserves inventory size");
                ItemStack actual=inv.getStackInSlot(cargoIndex(model));
                check(ItemStack.areItemStacksEqual(expected,actual),"NBT preserves item count/damage/tag in exact slot",stack(actual),stack(expected));
                eq(stone(inv),23,"NBT does not duplicate cargo");done=true;
            }
            tick++;
        }
    }
    private static int findSlot(Container c,IInventory inventory,int index) {
        for(Object raw:c.inventorySlots) {Slot s=(Slot)raw;if(s.isSlotInInventory(inventory,index))return s.slotNumber;}
        return -1;
    }
    private static int stone(ItemStack s) {return s!=null&&s.getItem()==net.minecraft.item.Item.getItemFromBlock(Blocks.stone)?s.stackSize:0;}
    private static int stone(IInventory inv) {int total=0;for(int i=0;i<inv.getSizeInventory();i++)total+=stone(inv.getStackInSlot(i));return total;}
    private static int totalStone(EntityPlayerMP p,IInventory inv) {return stone(inv)+stone(p.inventory)+stone(p.inventory.getItemStack());}
    private static Object stack(ItemStack s) {return s==null?null:Json.map("item",net.minecraft.item.Item.itemRegistry.getNameForObject(s.getItem()),"count",s.stackSize,"damage",s.getItemDamage(),"tag",s.hasTagCompound()?s.getTagCompound().toString():null);}
    private static List<Object> inventorySnapshot(IInventory inv) {List<Object> result=new ArrayList<Object>();for(int i=0;i<inv.getSizeInventory();i++)result.add(stack(inv.getStackInSlot(i)));return result;}
    private static final class UnsupportedClient extends Scenario {
        UnsupportedClient(Aircraft a) {super(a,"client_input_window_visual","UNSUPPORTED_CLIENT",
            "official/common/src/main/java/immersive_aircraft/client/AircraftInput.java:65-78",
            "official/common/src/main/java/immersive_aircraft/entity/VehicleEntity.java:694-708");}
        void start(Context c) throws BackendAdapter.Unsupported {throw new BackendAdapter.Unsupported("Dedicated-server FakePlayer cannot validate real keyboard/focus, client double-press R, real GUI window, packet transport, rendering or sound.");}
        void before(Context c) { }
        void after(Context c) { }
    }
}
