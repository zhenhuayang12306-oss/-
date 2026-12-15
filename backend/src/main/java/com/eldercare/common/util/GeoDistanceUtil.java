package com.eldercare.common.util;

/**
 * 离线地理距离计算工具类（Haversine 球面距离公式，零外部收费地图 API 依赖）
 */
public final class GeoDistanceUtil {
    private static final double EARTH_RADIUS_KM = 6371.0;

    private GeoDistanceUtil() {}

    /**
     * 计算两点经纬度间的球面距离（单位：千米）
     */
    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double radLat1 = Math.toRadians(lat1);
        double radLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(radLat1) * Math.cos(radLat2)
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return EARTH_RADIUS_KM * c;
    }

    /**
     * 计算两点经纬度间的球面距离（单位：米）
     */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        return distanceKm(lat1, lng1, lat2, lng2) * 1000.0;
    }
}
