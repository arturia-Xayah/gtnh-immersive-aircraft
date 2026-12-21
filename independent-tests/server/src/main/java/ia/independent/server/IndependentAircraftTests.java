package ia.independent.server;

import cpw.mods.fml.common.*;
import cpw.mods.fml.common.event.*;
import net.minecraft.command.*;
import net.minecraft.util.ChatComponentText;
import java.util.List;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeChunkManager;

/** Install on an isolated dedicated test server, never a player release dependency. */
@Mod(modid=IndependentAircraftTests.MOD_ID,name="Independent Aircraft Server Contracts",version="1.0.0",acceptableRemoteVersions="*")
public final class IndependentAircraftTests {
    public static final String MOD_ID="ia_independent_tests";
    private static BackendAdapter backend;
    private static IndependentAircraftTests ticketOwner;
    static Object ticketOwner() {return ticketOwner;}
    private static SuiteRunner runner;
    public static synchronized void install(BackendAdapter adapter) {
        if(adapter==null)throw new IllegalArgumentException("adapter is null");
        if(runner!=null&&runner.isRunning())throw new IllegalStateException("test session is active");
        backend=adapter;
    }
    @Mod.EventHandler public void init(FMLInitializationEvent event) {
        ticketOwner=this;
        ForgeChunkManager.setForcedChunkLoadingCallback(this,new ForgeChunkManager.LoadingCallback() {
            @Override public void ticketsLoaded(List<ForgeChunkManager.Ticket> tickets,World world) {
                // This test runner never resumes an interrupted session from disk.
                for(ForgeChunkManager.Ticket ticket:tickets)ForgeChunkManager.releaseTicket(ticket);
            }
        });
        runner=new SuiteRunner();
        FMLCommonHandler.instance().bus().register(runner);
    }
    @Mod.EventHandler public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new TestCommand());
    }
    @Mod.EventHandler public void serverStopping(FMLServerStoppingEvent event) {
        if(runner!=null)runner.cancel("server stopping");
    }
    private static BackendAdapter adapter() throws Exception {
        if(backend==null) {
            String name=System.getProperty("ia.independent.adapter","").trim();
            if(name.isEmpty())throw new IllegalStateException("No BackendAdapter: use -Dia.independent.adapter=<class> or install(adapter)");
            Object raw=Class.forName(name).getDeclaredConstructor().newInstance();
            if(!(raw instanceof BackendAdapter))throw new IllegalStateException(name+" does not implement ABI 1 BackendAdapter");
            backend=(BackendAdapter)raw;
        }
        return backend;
    }
    private static final class TestCommand extends CommandBase {
        @Override public String getCommandName() {return "ia_independent";}
        @Override public String getCommandUsage(ICommandSender s) {return "/ia_independent run [all|aircraft-id] | status | cancel";}
        @Override public int getRequiredPermissionLevel() {return 4;}
        @Override public void processCommand(ICommandSender sender,String[] args) {
            try {
                if(args.length==0||"status".equals(args[0])) {
                    sender.addChatMessage(new ChatComponentText(runner.status()));return;
                }
                if("cancel".equals(args[0])) {runner.cancel("operator cancelled");sender.addChatMessage(new ChatComponentText(runner.status()));return;}
                if(!"run".equals(args[0])||args.length>2)throw new IllegalArgumentException(getCommandUsage(sender));
                runner.begin(adapter(),args.length==2?args[1]:"all",sender);
                sender.addChatMessage(new ChatComponentText("Independent tests queued. "+runner.status()));
            } catch(Exception e) {throw new CommandException("Independent tests: "+e.getClass().getSimpleName()+": "+e.getMessage());}
        }
    }
}
