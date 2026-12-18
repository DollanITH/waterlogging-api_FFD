package dev.dollanith.waterlogged.client.model;

/** Helpers for looking up host models that do not declare Waterlogged's runtime-only property. */
public final class WaterloggedModelVariant {
    private WaterloggedModelVariant() {
    }

    public static String withoutUniversalWaterloggedProperty(String variant) {
        if (variant == null || variant.isEmpty()) {
            return variant;
        }

        StringBuilder result = new StringBuilder(variant.length());
        for (String property : variant.split(",", -1)) {
            if (property.startsWith("waterlogged=")) {
                continue;
            }
            if (result.length() > 0) {
                result.append(',');
            }
            result.append(property);
        }
        return result.toString();
    }
}
