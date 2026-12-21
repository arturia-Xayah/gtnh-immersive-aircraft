package immersive_aircraft.resources.bbmodel;

import java.util.Map;

/** Compiled arithmetic used by the pinned upstream models; no external expression runtime. */
public final class AnimationExpression {

    public interface Node {

        float value(Map<String, Float> variables);
    }

    private final String source;
    private int position;
    private final Node root;

    public AnimationExpression(String source) {
        this.source = source.trim();
        root = this.source.isEmpty() ? vars -> 0 : sum();
        whitespace();
        if (position != this.source.length()) throw error();
    }

    public float evaluate(Map<String, Float> variables) {
        return root.value(variables);
    }

    private Node sum() {
        Node node = product();
        while (true) {
            if (take('+')) {
                Node a = node, b = product();
                node = v -> a.value(v) + b.value(v);
            } else if (take('-')) {
                Node a = node, b = product();
                node = v -> a.value(v) - b.value(v);
            } else return node;
        }
    }

    private Node product() {
        Node node = atom();
        while (true) {
            if (take('*')) {
                Node a = node, b = atom();
                node = v -> a.value(v) * b.value(v);
            } else if (take('/')) {
                Node a = node, b = atom();
                node = v -> a.value(v) / b.value(v);
            } else return node;
        }
    }

    private Node atom() {
        if (take('-')) {
            Node a = atom();
            return v -> -a.value(v);
        }
        if (take('+')) return atom();
        if (take('(')) {
            Node a = sum();
            if (!take(')')) throw error();
            return a;
        }
        whitespace();
        int start = position;
        if (position < source.length()
            && (Character.isLetter(source.charAt(position)) || source.charAt(position) == '_')) {
            while (position < source.length()
                && (Character.isLetterOrDigit(source.charAt(position)) || "_.".indexOf(source.charAt(position)) >= 0))
                position++;
            String name = source.substring(start, position)
                .replace("variable.", "");
            return vars -> {
                Float value = vars.get(name);
                if (value == null) throw new IllegalArgumentException("Unknown animation variable " + name);
                return value;
            };
        }
        while (position < source.length()
            && (Character.isDigit(source.charAt(position)) || source.charAt(position) == '.')) position++;
        if (position < source.length() && (source.charAt(position) == 'e' || source.charAt(position) == 'E')) {
            position++;
            if (position < source.length() && (source.charAt(position) == '-' || source.charAt(position) == '+'))
                position++;
            while (position < source.length() && Character.isDigit(source.charAt(position))) position++;
        }
        if (start == position) throw error();
        float value = Float.parseFloat(source.substring(start, position));
        return vars -> value;
    }

    private void whitespace() {
        while (position < source.length() && Character.isWhitespace(source.charAt(position))) position++;
    }

    private boolean take(char token) {
        whitespace();
        if (position < source.length() && source.charAt(position) == token) {
            position++;
            return true;
        }
        return false;
    }

    private IllegalArgumentException error() {
        return new IllegalArgumentException("Unsupported animation expression at " + position + ": " + source);
    }
}
