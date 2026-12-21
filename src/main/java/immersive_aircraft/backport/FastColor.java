package immersive_aircraft.backport;

public final class FastColor {

    public static final class ARGB32 {

        public static int color(int a, int r, int g, int b) {
            return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
        }
    }
}
