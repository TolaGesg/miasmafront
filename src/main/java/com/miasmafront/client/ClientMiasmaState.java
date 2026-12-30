package com.miasmafront.client;

/**
 * 客户端毒雾状态缓存 + 视觉迷雾平滑过渡插值
 */
public class ClientMiasmaState {
    private static float exposure = 0.0f;
    private static int effectiveLevel = 0;
    private static int globalLevel = 0;
    private static int purifierStrength = 0;
    private static double miasmaHeight = -999.0;
    private static int currentDay = 1;
    private static boolean stormActive = false;
    private static boolean detectorActive = false;
    private static boolean stormWarningDay = false;
    private static int maskOverloadMult = 1;

    // 0.0（晴朗）~ 1.0（浓毒雾）平滑过渡因子
    private static float smoothFogFactor = 0.0f;

    public static void update(float exp, int effLvl, int globLvl, int purStr, double height, int day,
                              boolean storm, boolean detector, boolean warnDay, int overloadMult) {
        exposure = exp;
        effectiveLevel = effLvl;
        globalLevel = globLvl;
        purifierStrength = purStr;
        miasmaHeight = height;
        currentDay = day;
        stormActive = storm;
        detectorActive = detector;
        stormWarningDay = warnDay;
        maskOverloadMult = Math.max(1, overloadMult);
    }

    public static void tickSmooth() {
        float target;
        if (effectiveLevel > 0) {
            target = stormActive ? 1.0f : Math.min(0.95f, 0.35f + effectiveLevel * 0.06f);
        } else {
            target = 0.0f;
        }
        smoothFogFactor += (target - smoothFogFactor) * 0.08f;
        if (Math.abs(target - smoothFogFactor) < 0.002f) {
            smoothFogFactor = target;
        }
    }

    public static void reset() {
        exposure = 0.0f;
        effectiveLevel = 0;
        globalLevel = 0;
        purifierStrength = 0;
        miasmaHeight = -999.0;
        currentDay = 1;
        stormActive = false;
        detectorActive = false;
        stormWarningDay = false;
        maskOverloadMult = 1;
        smoothFogFactor = 0.0f;
    }

    public static boolean isStormActive() { return stormActive; }

    public static boolean isDetectorActive() { return detectorActive; }

    public static boolean isStormWarningDay() { return stormWarningDay; }

    public static int getMaskOverloadMult() { return maskOverloadMult; }

    public static float getExposure() {
        return exposure;
    }

    public static int getEffectiveLevel() {
        return effectiveLevel;
    }

    public static int getGlobalLevel() {
        return globalLevel;
    }

    public static int getPurifierStrength() {
        return purifierStrength;
    }

    public static double getMiasmaHeight() {
        return miasmaHeight;
    }

    public static int getCurrentDay() {
        return currentDay;
    }

    public static float getSmoothFogFactor() {
        return smoothFogFactor;
    }
}
