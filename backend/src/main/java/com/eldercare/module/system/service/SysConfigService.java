package com.eldercare.module.system.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eldercare.common.exception.BusinessException;
import com.eldercare.common.result.ErrorCode;
import com.eldercare.module.system.entity.SysConfig;
import com.eldercare.module.system.mapper.SysConfigMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 系统动态业务参数配置服务（Redis 缓存 + 后台热更新）
 */
@Service
@RequiredArgsConstructor
public class SysConfigService {

    private static final String CACHE_PREFIX = "sys:config:key:";

    private final SysConfigMapper sysConfigMapper;
    private final StringRedisTemplate redisTemplate;

    public String getString(String key, String defaultVal) {
        try {
            String cached = redisTemplate.opsForValue().get(CACHE_PREFIX + key);
            if (cached != null) {
                return cached;
            }
        } catch (Exception ignored) {
            // Redis 临时不可用时降级读库
        }
        SysConfig cfg = sysConfigMapper.selectOne(
                new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, key));
        if (cfg == null) {
            return defaultVal;
        }
        try {
            redisTemplate.opsForValue().set(CACHE_PREFIX + key, cfg.getConfigValue(), Duration.ofMinutes(30));
        } catch (Exception ignored) {}
        return cfg.getConfigValue();
    }

    public double getDouble(String key, double defaultVal) {
        try {
            return Double.parseDouble(getString(key, String.valueOf(defaultVal)));
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    public int getInt(String key, int defaultVal) {
        try {
            return Integer.parseInt(getString(key, String.valueOf(defaultVal)));
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    public BigDecimal getDecimal(String key, String defaultVal) {
        try {
            return new BigDecimal(getString(key, defaultVal));
        } catch (NumberFormatException e) {
            return new BigDecimal(defaultVal);
        }
    }

    public List<SysConfig> listConfigs(String group) {
        LambdaQueryWrapper<SysConfig> qw = new LambdaQueryWrapper<>();
        if (group != null && !group.isBlank()) {
            qw.eq(SysConfig::getConfigGroup, group);
        }
        qw.orderByAsc(SysConfig::getConfigGroup, SysConfig::getId);
        return sysConfigMapper.selectList(qw);
    }

    @Transactional(rollbackFor = Exception.class)
    public void updateDispatchWeights(double wDistance, double wSkill, double wRating, double wLoad, Long operatorId) {
        if (wDistance < 0 || wSkill < 0 || wRating < 0 || wLoad < 0) {
            throw new BusinessException(ErrorCode.WEIGHT_SUM_INVALID);
        }
        double sum = wDistance + wSkill + wRating + wLoad;
        if (Math.abs(sum - 1.0) > 1e-4) {
            throw new BusinessException(ErrorCode.WEIGHT_SUM_INVALID);
        }
        Map<String, String> updates = new HashMap<>();
        updates.put("dispatch.weight.distance", String.format("%.4f", wDistance));
        updates.put("dispatch.weight.skill", String.format("%.4f", wSkill));
        updates.put("dispatch.weight.rating", String.format("%.4f", wRating));
        updates.put("dispatch.weight.load", String.format("%.4f", wLoad));
        batchUpdate(updates, operatorId);
    }

    @Transactional(rollbackFor = Exception.class)
    public void batchUpdate(Map<String, String> updates, Long operatorId) {
        for (Map.Entry<String, String> entry : updates.entrySet()) {
            SysConfig existing = sysConfigMapper.selectOne(
                    new LambdaQueryWrapper<SysConfig>().eq(SysConfig::getConfigKey, entry.getKey()));
            if (existing != null) {
                existing.setConfigValue(entry.getValue());
                existing.setUpdatedBy(operatorId);
                sysConfigMapper.updateById(existing);
            }
            try {
                redisTemplate.delete(CACHE_PREFIX + entry.getKey());
            } catch (Exception ignored) {}
        }
    }
}
