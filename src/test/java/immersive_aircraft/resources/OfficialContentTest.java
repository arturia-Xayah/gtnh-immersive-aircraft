package immersive_aircraft.resources;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Map;
import java.util.stream.Stream;

import net.minecraft.util.ResourceLocation;

import org.junit.Test;

import com.google.gson.JsonParser;

import immersive_aircraft.compat.Vec3f;
import immersive_aircraft.compat.Vector4f;
import immersive_aircraft.item.upgrade.AircraftStat;
import immersive_aircraft.item.upgrade.AircraftUpgrade;
import immersive_aircraft.resources.bbmodel.AnimationExpression;
import immersive_aircraft.resources.bbmodel.BBFace;
import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.resources.bbmodel.BBPose;

public class OfficialContentTest {

    private static final Path ASSETS = Paths.get("src/main/resources/assets/immersive_aircraft");

    private BBModel model(Path file) throws Exception {
        try (Reader r = Files.newBufferedReader(file)) {
            return new BBModel(
                new JsonParser().parse(r)
                    .getAsJsonObject(),
                new ResourceLocation("immersive_aircraft", "objects/" + file.getFileName()));
        }
    }

    @Test
    public void allOfficialBinaryAssetsAreByteExact() throws Exception {
        Path upstream = Paths.get("upstream/official/common/src/main/resources/assets/immersive_aircraft");
        int count = 0;
        try (Stream<Path> paths = Files.walk(upstream)) {
            for (Path p : (Iterable<Path>) paths.filter(Files::isRegularFile)::iterator) {
                if (!p.toString()
                    .matches(".*\\.(png|ogg|bbmodel|obj)$")) continue;
                Path actual = ASSETS.resolve(
                    upstream.relativize(p)
                        .toString()
                        .replace('\\', '/')
                        .replace("textures/item/", "textures/items/"));
                assertArrayEquals(p.toString(), Files.readAllBytes(p), Files.readAllBytes(actual));
                count++;
            }
        }
        assertEquals(77, count);
    }

    @Test
    public void everyOfficialAnimatedPoseProducesFiniteGeometry() throws Exception {
        int count = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(ASSETS.resolve("objects"), "*.bbmodel")) {
            for (Path file : files) {
                BBModel model = model(file);
                for (int sample = 0; sample < 4; sample++) {
                    Map<String, Float> vars = BBPose.variables();
                    final int state = sample;
                    vars.replaceAll((k, v) -> state * 0.23f);
                    vars.put("engine_rotation", sample * 13f);
                    final int[] vertices = { 0 };
                    BBPose.walk(model, vars, o -> true, (o, faces, p, n, path) -> {
                        for (BBFace face : faces.getFaces()) for (BBFace.BBVertex v : face.vertices) {
                            Vector4f vertex = new Vector4f(v.x, v.y, v.z, 1);
                            vertex.transform(p);
                            Vec3f normal = new Vec3f(v.nx, v.ny, v.nz);
                            normal.transform(n);
                            assertTrue(
                                file + " " + path,
                                Float.isFinite(
                                    vertex.getX() + vertex
                                        .getY() + vertex.getZ() + normal.getX() + normal.getY() + normal.getZ()));
                            vertices[0]++;
                        }
                    });
                    assertTrue(vertices[0] > 0);
                }
                count++;
            }
        }
        assertEquals(11, count);
    }

    @Test
    public void animationVariablesRemainIndependentBetweenVehicles() {
        AnimationExpression expression = new AnimationExpression(
            "-(1-variable.turret_cooldown)*20 + variable.engine_rotation * 2");
        Map<String, Float> first = BBPose.variables(), second = BBPose.variables();
        first.put("turret_cooldown", 0.5f);
        first.put("engine_rotation", 3f);
        second.put("turret_cooldown", 1f);
        second.put("engine_rotation", 7f);
        assertEquals(-4, expression.evaluate(first), 0);
        assertEquals(14, expression.evaluate(second), 0);
        assertEquals(-4, expression.evaluate(first), 0);
    }

    @Test
    public void officialDataPreservesLayoutAndUpgradeSemantics() {
        for (String name : Arrays
            .asList("airship", "cargo_airship", "biplane", "gyrodyne", "quadrocopter", "warship", "bamboo_hopper")) {
            AircraftData data = AircraftData.get(name);
            assertFalse(data.passengers.isEmpty());
            assertTrue(data.inventory.getInventorySize() > 0);
            for (int i = 0; i < data.passengers.size(); i++) assertEquals(
                i + 1,
                data.passengers.get(i)
                    .size());
            for (int i = 0; i < data.inventory.getInventorySize(); i++) assertEquals(
                i,
                data.inventory.getSlots()
                    .get(i).index);
        }
        assertEquals(0.0275f, AircraftData.get("biplane").properties.get("engineSpeed"), 0);
        assertEquals(1.25f, AircraftData.get("biplane").properties.get("fuel"), 0);
        AircraftUpgrade hud = AircraftUpgrade.load("gyroscope_hud");
        assertEquals(-1, hud.get(AircraftStat.HUD), 0);
        assertEquals(0.03f, hud.get(AircraftStat.STABILIZER), 0);
        assertEquals(
            0.3f,
            AircraftUpgrade.load("nether_engine")
                .get(AircraftStat.ENGINE_SPEED),
            0);
    }
}
