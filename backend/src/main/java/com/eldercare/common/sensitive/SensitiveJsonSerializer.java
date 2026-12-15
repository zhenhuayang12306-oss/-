package com.eldercare.common.sensitive;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.BeanProperty;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.ser.ContextualSerializer;

import java.io.IOException;
import java.util.Objects;

/**
 * Jackson 动态脱敏序列化器：依据当前用户角色、网格归属、履约状态与明文审计放行标记动态输出
 */
public class SensitiveJsonSerializer extends JsonSerializer<String> implements ContextualSerializer {

    private final SensitiveType type;

    public SensitiveJsonSerializer() {
        this.type = SensitiveType.PHONE;
    }

    public SensitiveJsonSerializer(SensitiveType type) {
        this.type = type;
    }

    @Override
    public void serialize(String value, JsonGenerator gen, SerializerProvider serializers) throws IOException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        if (shouldShowPlain(gen.getCurrentValue())) {
            gen.writeString(value);
        } else {
            gen.writeString(MaskUtil.mask(value, type));
        }
    }

    private boolean shouldShowPlain(Object currentBean) {
        SensitiveContext ctx = SensitiveContextHolder.get();
        if (ctx == null) {
            return false;
        }
        // 1. 居委会管理员调用强审计 /unmask 接口时放行全明文
        if (ctx.isForceUnmask() && ctx.hasRole("ROLE_ADMIN")) {
            return true;
        }
        if (!(currentBean instanceof ElderDataScoped scoped)) {
            return false;
        }

        // 2. 老人本人或已绑定亲属：电话、门牌、健康备注明文，身份证仍保护
        Long elderId = scoped.getScopedElderId();
        if (elderId != null && ctx.getAllowedElderIds().contains(elderId)) {
            return type != SensitiveType.ID_CARD;
        }

        // 3. 社区网格员：仅本网格老人可见电话、门牌、健康备注（身份证始终脱敏）；跨网格全脱敏
        if (ctx.hasRole("ROLE_GRID_WORKER")
                && ctx.getUserGridId() != null
                && Objects.equals(ctx.getUserGridId(), scoped.getScopedGridId())) {
            return type != SensitiveType.ID_CARD;
        }

        // 4. 志愿者：仅在本人已接单且处于 ACCEPTED / IN_SERVICE 履约期可见目标老人电话与门牌
        if (ctx.hasRole("ROLE_VOLUNTEER")
                && scoped.isScopedInFulfillment()
                && ctx.getUserId() != null
                && Objects.equals(ctx.getUserId(), scoped.getScopedVolunteerUserId())) {
            return type == SensitiveType.PHONE || type == SensitiveType.ROOM_NO;
        }

        // 5. 居委会管理员常规列表/详情默认全部脱敏
        return false;
    }

    @Override
    public JsonSerializer<?> createContextual(SerializerProvider prov, BeanProperty property) {
        if (property != null) {
            Sensitive ann = property.getAnnotation(Sensitive.class);
            if (ann == null) {
                ann = property.getContextAnnotation(Sensitive.class);
            }
            if (ann != null) {
                return new SensitiveJsonSerializer(ann.value());
            }
        }
        return this;
    }
}
