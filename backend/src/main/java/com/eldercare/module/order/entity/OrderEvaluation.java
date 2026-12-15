package com.eldercare.module.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("order_evaluation")
public class OrderEvaluation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long evaluatorUserId;
    private Integer elderRating;
    private String elderComment;
    private Integer isComplaint;
    private String complaintReason;
    private String volunteerFeedback;
    private Integer isAutoRated;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
