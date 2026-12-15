package com.eldercare.common.sensitive;

/**
 * 敏感字段掩码工具类
 */
public final class MaskUtil {
    private MaskUtil() {}

    public static String mask(String raw, SensitiveType type) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        return switch (type) {
            case ID_CARD -> maskIdCard(raw);
            case PHONE -> maskPhone(raw);
            case ROOM_NO -> maskRoomNo(raw);
            case HEALTH_NOTE -> "[已脱敏健康照护备注]";
        };
    }

    public static String maskIdCard(String idCard) {
        if (idCard.length() < 8) {
            return "****";
        }
        return idCard.substring(0, 3) + "***********" + idCard.substring(idCard.length() - 4);
    }

    public static String maskPhone(String phone) {
        if (phone.length() < 7) {
            return "****";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    public static String maskRoomNo(String roomNo) {
        if (roomNo.length() <= 2) {
            return "**室";
        }
        return roomNo.substring(0, Math.min(2, roomNo.length())) + "****";
    }
}
