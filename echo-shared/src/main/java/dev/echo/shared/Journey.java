package dev.echo.shared;

/** Content identifiers stay the same on each Forge branch. */
public enum Journey {
    VEIN("vein", "lens", 6),
    LEAF("leaf", "grove", 8),
    TIDE("tide", "talisman", 3),
    EMBER("ember", "vessel", 5),
    VOID("void", "spindle", 4),
    TRAIL("trail", "wayfinder", 3);

    public final String key;
    public final String recipe;
    public final int threshold;

    Journey(String key, String recipe, int threshold) {
        this.key = key;
        this.recipe = recipe;
        this.threshold = threshold;
    }

    public String translation(String detail) {
        return "echo.journal." + key + "." + detail;
    }

    public static String region(int x, int z) {
        return (x >> 7) + "," + (z >> 7);
    }
}
