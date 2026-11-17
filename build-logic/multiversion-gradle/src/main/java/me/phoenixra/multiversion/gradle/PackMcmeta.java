package me.phoenixra.multiversion.gradle;

/**
 * The pack.mcmeta of a mod, which Minecraft reads as a resource pack and as a data pack.
 */
final class PackMcmeta {
    private static final int LAST_FORMAT_WITHOUT_MINOR = 64;

    private PackMcmeta() {
    }

    // Weirdest thing: pack.mcmeta here is for both resource and data pack,
    // although they have different versioning, but in pack.mcmeta no separation for that...
    static String json(MinecraftVersion minecraft, String description) {
        StringBuilder json = new StringBuilder()
                .append("{\n")
                .append("  \"pack\": {\n")
                .append("    \"description\": ").append(quote(description)).append(",\n")
                .append("    \"pack_format\": ").append(minecraft.resourcePackFormat());
        if (minecraft.resourcePackFormat() > LAST_FORMAT_WITHOUT_MINOR) {
            int newest = Math.max(minecraft.resourcePackFormat(), minecraft.dataPackFormat());
            json.append(",\n    \"supported_formats\": [").append(LAST_FORMAT_WITHOUT_MINOR).append(", ").append(newest)
                    .append("],\n    \"min_format\": ").append(LAST_FORMAT_WITHOUT_MINOR)
                    .append(",\n    \"max_format\": ").append(newest);
        }
        return json.append("\n  }\n}\n").toString();
    }

    private static String quote(String text) {
        StringBuilder quoted = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '"' -> quoted.append("\\\"");
                case '\\' -> quoted.append("\\\\");
                case '\n' -> quoted.append("\\n");
                case '\r' -> quoted.append("\\r");
                case '\t' -> quoted.append("\\t");
                default -> {
                    if (c < 0x20) {
                        quoted.append(String.format("\\u%04x", (int) c));
                    } else {
                        quoted.append(c);
                    }
                }
            }
        }
        return quoted.append('"').toString();
    }
}
