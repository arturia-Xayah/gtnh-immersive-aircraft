package immersive_aircraft.backport;

/** Vanilla 1.12 dye palette, indexed by legacy dye metadata. */
public final class DyeColor {

    private static final int[] COLORS = { 0x1D1D21, 0xB02E26, 0x5E7C16, 0x835432, 0x3C44AA, 0x8932B8, 0x169C9C,
        0x9D9D97, 0x474F52, 0xF38BAA, 0x80C71F, 0xFED83D, 0x3AB3DA, 0xC74EBD, 0xF9801D, 0xF9FFFE };
    public static final DyeColor WHITE = byDyeDamage(15);
    private final int color;

    private DyeColor(int c) {
        color = c;
    }

    public static DyeColor byDyeDamage(int meta) {
        return new DyeColor(COLORS[meta & 15]);
    }

    public float[] getColorComponentValues() {
        return new float[] { ((color >> 16) & 255) / 255f, ((color >> 8) & 255) / 255f, (color & 255) / 255f };
    }
}
