package ru.dfcraft.client;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

/**
 * Detect OptiFine / Iris (Oculus) without making them a compile-time dependency.
 *
 * <p>Раньше собственный post-chain отключался при одном факте OptiFine/Iris в игре. Для Iris/Oculus это
 * слишком грубо: без включённого шейдерпака их пайплайн ничего не ломает, и серый фильтр мог просто
 * пропадать. Теперь свой PostChain отключается:
 * <ul>
 *   <li>при OptiFine — как раньше (он подменяет framebuffer даже без шейдеров);</li>
 *   <li>при Iris/Oculus — только когда шейдерпак действительно включён ({@code IrisApi.isShaderPackInUse}).</li>
 * </ul>
 * Если спросить Iris не удалось, считаем шейдерпак включённым: лучше показать встроенный
 * greyscale-фолбэк {@link GreyWorldEffect}, чем чёрный горизонт.
 */
final class OptiFineCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    private OptiFineCompat() {}

    private static final boolean OPTIFINE = detectPresent(
        "net.optifine.Config", "optifine.Config", "net.optifine.shaders.Shaders");
    private static final boolean IRIS = detectPresent(
        "net.irisshaders.iris.Iris", "net.irisshaders.iris.api.v0.IrisApi");

    static boolean isPresent() {
        return OPTIFINE || IRIS;
    }

    /** OptiFine подменяет часть framebuffer-пайплайна, Iris — только при активном шейдерпаке. */
    static boolean shouldDisableOwnPostProcessing() {
        if (OPTIFINE) return true;
        if (IRIS) return irisShaderPackInUse();
        return false;
    }

    /**
     * Спрашиваем Iris API рефлексией: {@code IrisApi.getInstance().isShaderPackInUse()}.
     * Без ответа считаем, что шейдерпак включён (см. javadoc класса).
     */
    private static boolean irisShaderPackInUse() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object instance = api.getMethod("getInstance").invoke(null);
            Object inUse = api.getMethod("isShaderPackInUse").invoke(instance);
            if (inUse instanceof Boolean flag) return flag;
            return true;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
            LOGGER.debug("DFcraft: не удалось спросить Iris о шейдерпаке, свой пост-процесс отключён", e);
            return true;
        }
    }

    private static boolean detectPresent(String... classes) {
        ClassLoader[] classLoaders = {
            OptiFineCompat.class.getClassLoader(),
            Thread.currentThread().getContextClassLoader()
        };
        for (ClassLoader classLoader : classLoaders) {
            if (classLoader == null) continue;
            for (String className : classes) {
                try {
                    Class.forName(className, false, classLoader);
                    return true;
                } catch (ClassNotFoundException | LinkageError ignored) {
                    String resource = className.replace('.', '/') + ".class";
                    if (classLoader.getResource(resource) != null) return true;
                }
            }
        }
        return false;
    }
}
