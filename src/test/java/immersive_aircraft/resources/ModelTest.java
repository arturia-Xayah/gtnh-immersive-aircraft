package immersive_aircraft.resources;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.Reader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import net.minecraft.util.ResourceLocation;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import immersive_aircraft.resources.bbmodel.BBModel;
import immersive_aircraft.util.obj.Face;
import immersive_aircraft.util.obj.FaceVertex;
import immersive_aircraft.util.obj.Mesh;

public class ModelTest {

    @Test
    public void bundledBlockbenchModelsBakeWithoutMissingTexturesOrNonfiniteVertices() throws Exception {
        int count = 0;
        Path resources = Paths.get("src/main/resources/assets/immersive_aircraft");
        try (DirectoryStream<Path> files = Files.newDirectoryStream(resources.resolve("objects"), "*.bbmodel")) {
            for (Path file : files) {
                JsonObject json;
                try (Reader reader = Files.newBufferedReader(file)) {
                    json = new JsonParser().parse(reader)
                        .getAsJsonObject();
                }
                ResourceLocation id = new ResourceLocation("immersive_aircraft", "objects/" + file.getFileName());
                BBModelBridge.Baked baked = BBModelBridge.bake(new BBModel(json, id), id);
                assertFalse(file.toString(), baked.meshes.isEmpty());
                for (ResourceLocation texture : baked.textures)
                    assertTrue(texture.toString(), Files.isRegularFile(resources.resolve(texture.getResourcePath())));
                for (Mesh mesh : baked.meshes.values())
                    for (Face face : mesh.faces) for (FaceVertex vertex : face.vertices) {
                        assertTrue(file + " x", Float.isFinite(vertex.v.x));
                        assertTrue(file + " y", Float.isFinite(vertex.v.y));
                        assertTrue(file + " z", Float.isFinite(vertex.v.z));
                        assertTrue(file + " normal", Float.isFinite(vertex.n.x + vertex.n.y + vertex.n.z));
                    }
                count++;
            }
        }
        assertTrue("Must validate real bundled models", count >= 2);
    }

    @Test
    public void bonePivotIsNotTranslatedTwice() {
        JsonObject json = new JsonParser().parse(
            "{\"meta\":{\"format_version\":\"4.0\",\"model_format\":\"free\"},\"resolution\":{\"width\":16,\"height\":16},\"textures\":[],\"elements\":[],\"outliner\":[{\"uuid\":\"pivot\",\"name\":\"pivot\",\"origin\":[16,32,48],\"children\":[]}]}")
            .getAsJsonObject();
        ResourceLocation id = new ResourceLocation("immersive_aircraft", "test");
        float[] pivot = BBModelBridge.bake(new BBModel(json, id), id).pivots.get("pivot");
        assertArrayEquals(new float[] { 1, 2, 3 }, pivot, 0.00001f);
    }
}
