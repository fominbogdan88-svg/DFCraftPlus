package ru.dfcraft;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client-only accessibility options; contains no client game classes. */
public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue GREY_ENABLED;
    public static final ForgeConfigSpec.DoubleValue GREY_INTENSITY;
    public static final ForgeConfigSpec.BooleanValue REDUCE_FLASHES;
    public static final ForgeConfigSpec.BooleanValue REDUCE_MOTION;
    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("accessibility");
        GREY_ENABLED = builder.comment("Enable the Grey World colour filter.").define("greyWorldFilter", true);
        GREY_INTENSITY = builder.comment("Filter intensity from 0 to 1.").defineInRange("greyWorldIntensity", 1.0, 0.0, 1.0);
        REDUCE_FLASHES = builder.comment("Do not flash the screen: the LIPSTICK alert and other full-screen "
                + "tints stay steady instead of blinking. Recommended for photosensitivity.")
            .define("reduceFlashes", false);
        REDUCE_MOTION = builder.comment("Reduce camera/GUI motion effects (shader wobble, fast transitions).")
            .define("reduceMotion", false);
        builder.pop();
        SPEC = builder.build();
    }
    private ClientConfig() { }
}
