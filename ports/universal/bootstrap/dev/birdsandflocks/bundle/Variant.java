package dev.birdsandflocks.bundle;


final class Variant {
    /** Each loader's build of each Minecraft version lives in its own package inside the shared family JAR. */
    static String implementation(String minecraft, String loader) {
        // NeoForge 1.21.1 keeps the public class names that Witchcraft links against.
        if (loader.equals("neoforge") && minecraft.equals("1.21.1")) return "dev.birdsandflocks";
        return "dev.birdsandflocks.variant." + loader + "." + subpackage(minecraft);
    }

    static String subpackage(String minecraft) {
        if (!minecraft.matches("[0-9]+(?:\\.[0-9]+)+")) {
            throw new IllegalArgumentException("Invalid Minecraft release version " + minecraft);
        }
        return "mc" + minecraft.replace('.', '_');
    }

    static Object initialize(String packageName, String className, Class<?>[] types, Object... arguments) {
        try {
            return Class.forName(packageName + "." + className).getConstructor(types).newInstance(arguments);
        } catch (ReflectiveOperationException ex) {
            throw new IllegalStateException("Could not load Birds and Flocks implementation " + packageName, ex);
        }
    }

    private Variant() {}
}
