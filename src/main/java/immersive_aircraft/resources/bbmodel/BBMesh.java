package immersive_aircraft.resources.bbmodel;

import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import immersive_aircraft.Main;

public class BBMesh extends BBObject implements BBFaceContainer {

    public final List<BBFace> faces = new LinkedList<>();

    private static Map<String, float[]> getArrayMap(JsonElement element, int size) {
        Map<String, float[]> vertices = new HashMap<>();
        element.getAsJsonObject()
            .entrySet()
            .forEach(entry -> {
                float[] v = new float[size];
                for (int i = 0; i < size; i++) {
                    v[i] = entry.getValue()
                        .getAsJsonArray()
                        .get(i)
                        .getAsFloat();
                }
                vertices.put(entry.getKey(), v);
            });
        return vertices;
    }

    private static float[] getNormal(List<String> vertexIdentifiers, Map<String, float[]> positions) {
        // Newell's method uses every edge, so collinear first triples are safe.
        float[] normal = new float[3];
        for (int i = 0; i < vertexIdentifiers.size(); i++) {
            float[] p = positions.get(vertexIdentifiers.get(i));
            float[] q = positions.get(vertexIdentifiers.get((i + 1) % vertexIdentifiers.size()));
            normal[0] += (p[1] - q[1]) * (p[2] + q[2]);
            normal[1] += (p[2] - q[2]) * (p[0] + q[0]);
            normal[2] += (p[0] - q[0]) * (p[1] + q[1]);
        }
        float length = (float) Math.sqrt(normal[0] * normal[0] + normal[1] * normal[1] + normal[2] * normal[2]);
        // Upstream contains a zero-area sail face. Keep its vertices for animation,
        // but never send a NaN normal to the graphics driver.
        if (length < 1.0e-8f) return new float[] { 0, 1, 0 };
        for (int i = 0; i < 3; i++) normal[i] /= length;

        return normal;
    }

    public BBMesh(JsonObject element, BBModel model) {
        super(element);

        // Get the vertex positions
        Map<String, float[]> positions = getArrayMap(element.get("vertices"), 3);

        element.get("faces")
            .getAsJsonObject()
            .entrySet()
            .forEach(face -> {
                JsonObject faceObject = face.getValue()
                    .getAsJsonObject();

                if (!BBUtils.isNull(faceObject, "texture")) {
                    // Get the texture
                    int id = BBUtils.getIntElement(faceObject, "texture");
                    BBTexture texture = model.getTexture(id);

                    // Get the uv
                    Map<String, float[]> uvs = getArrayMap(faceObject.get("uv"), 2);

                    // Get the vertex identifiers spanning the face
                    List<String> vertexIdentifiers = new LinkedList<>();
                    for (JsonElement jsonElement : faceObject.getAsJsonArray("vertices")) {
                        vertexIdentifiers.add(jsonElement.getAsString());
                    }

                    if (vertexIdentifiers.size() != 4) {
                        Main.LOGGER.warn("Non-quad face found in model: {}!", model.id);
                    } else {
                        // Get normal vector
                        float[] n = getNormal(vertexIdentifiers, positions);
                        int index = 0;
                        BBFace.BBVertex[] vertices = new BBFace.BBVertex[4];
                        for (String identifier : vertexIdentifiers) {
                            float[] uv = uvs.get(identifier);
                            float[] pos = positions.get(identifier);

                            float textureWidth = model.getTextureWidth(texture);
                            float textureHeight = model.getTextureHeight(texture);

                            BBFace.BBVertex vd = new BBFace.BBVertex();
                            vd.x = pos[0] / 16.0f;
                            vd.y = pos[1] / 16.0f;
                            vd.z = pos[2] / 16.0f;
                            vd.nx = n[0];
                            vd.ny = n[1];
                            vd.nz = n[2];
                            vd.u = uv[0] / textureWidth;
                            vd.v = uv[1] / textureHeight;
                            vertices[index++] = vd;
                        }

                        BBFace f = new BBFace(vertices);
                        f.texture = texture;
                        this.faces.add(f);
                    }
                }
            });
    }

    @Override
    public Iterable<BBFace> getFaces() {
        return faces;
    }
}
