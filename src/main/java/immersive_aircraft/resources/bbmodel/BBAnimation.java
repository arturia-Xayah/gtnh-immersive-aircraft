package immersive_aircraft.resources.bbmodel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/** Blockbench channels from the pinned official model format, evaluated with per-entity variables. */
public final class BBAnimation {

    public enum Channel {
        POSITION,
        ROTATION,
        SCALE
    }

    private static final class Frame {

        float time;
        AnimationExpression[] axes = new AnimationExpression[3];

        float[] evaluate(Map<String, Float> variables) {
            return new float[] { axes[0].evaluate(variables), axes[1].evaluate(variables),
                axes[2].evaluate(variables) };
        }
    }

    private final Map<String, Map<Channel, List<Frame>>> animators = new HashMap<>();
    public final float length;

    public BBAnimation(JsonObject json) {
        length = json.get("length")
            .getAsFloat();
        if (!json.has("animators")) return;
        for (Map.Entry<String, JsonElement> animator : json.getAsJsonObject("animators")
            .entrySet()) {
            Map<Channel, List<Frame>> channels = new EnumMap<>(Channel.class);
            JsonArray keyframes = animator.getValue()
                .getAsJsonObject()
                .getAsJsonArray("keyframes");
            if (keyframes == null) continue;
            for (JsonElement e : keyframes) {
                JsonObject k = e.getAsJsonObject();
                Channel channel = Channel.valueOf(
                    k.get("channel")
                        .getAsString()
                        .toUpperCase(Locale.ROOT));
                Frame f = new Frame();
                f.time = k.get("time")
                    .getAsFloat();
                JsonObject data = k.getAsJsonArray("data_points")
                    .get(0)
                    .getAsJsonObject();
                String[] names = { "x", "y", "z" };
                for (int i = 0; i < 3; i++) f.axes[i] = new AnimationExpression(
                    data.get(names[i])
                        .getAsString());
                channels.computeIfAbsent(channel, c -> new ArrayList<>())
                    .add(f);
            }
            for (List<Frame> frames : channels.values()) frames.sort(Comparator.comparingDouble(f -> f.time));
            animators.put(animator.getKey(), channels);
        }
    }

    public float[] sample(String uuid, Channel channel, float time, Map<String, Float> variables) {
        List<Frame> frames = animators.containsKey(uuid) ? animators.get(uuid)
            .get(channel) : null;
        if (frames == null || frames.isEmpty())
            return channel == Channel.SCALE ? new float[] { 1, 1, 1 } : new float[3];
        if (frames.size() == 1) return frames.get(0)
            .evaluate(variables);
        time = length > 0 ? (time % length + length) % length : 0;
        int i = 0;
        while (i + 1 < frames.size() && frames.get(i + 1).time <= time) i++;
        Frame a = frames.get(i), b = frames.get((i + 1) % frames.size());
        float end = b.time <= a.time ? b.time + length : b.time;
        float delta = end == a.time ? 0 : Math.max(0, Math.min(1, (time - a.time) / (end - a.time)));
        float[] first = a.evaluate(variables), second = b.evaluate(variables);
        for (int j = 0; j < 3; j++) first[j] += delta * (second[j] - first[j]);
        return first;
    }
}
