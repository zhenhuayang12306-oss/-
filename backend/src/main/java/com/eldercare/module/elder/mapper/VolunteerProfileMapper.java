package com.eldercare.module.elder.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eldercare.module.elder.entity.VolunteerProfile;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface VolunteerProfileMapper extends BaseMapper<VolunteerProfile> {

    @Update("UPDATE volunteer_profile SET active_order_count = active_order_count + 1 WHERE user_id = #{userId}")
    int incrementActiveOrderCount(@Param("userId") Long userId);

    @Update("UPDATE volunteer_profile SET active_order_count = GREATEST(0, active_order_count - 1) WHERE user_id = #{userId}")
    int decrementActiveOrderCount(@Param("userId") Long userId);
}
