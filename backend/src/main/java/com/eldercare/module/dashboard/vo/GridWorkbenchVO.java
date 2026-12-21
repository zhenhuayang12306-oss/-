package com.eldercare.module.dashboard.vo;

import com.eldercare.common.sensitive.ElderDataScoped;
import com.eldercare.common.sensitive.Sensitive;
import com.eldercare.common.sensitive.SensitiveType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.List;

/**
 * 社区网格员一线工作台强类型聚合 VO
 * 所有含老人联系电话与详细门牌的子项均实现 ElderDataScoped 并标注 @Sensitive，由 Jackson 统一执行动态脱敏策略
 */
@Data
public class GridWorkbenchVO {

    private GridSummaryVO grid;
    private List<PendingOrderItemVO> pendingOrders;
    private List<ReviewOrderItemVO> reviewOrders;
    private List<FocusElderItemVO> focusElders;

    @Data
    public static class GridSummaryVO {
        private Long gridId;
        private String gridCode;
        private String gridName;
        private int elderCount;
        private long focusElderCount;
        private long noPhoneCount;
        private int pendingOrderCount;
        private int reviewOrderCount;
        private long pendingExchangeCount;
        private List<BuildingCardVO> buildings;
    }

    @Data
    public static class BuildingCardVO {
        private Long buildingId;
        private String buildingName;
        private long elderCount;
        private long noPhoneCount;
        private long alertCount;
    }

    @Data
    public static class PendingOrderItemVO implements ElderDataScoped {
        private Long orderId;
        private String orderNo;
        @JsonIgnore
        private Long elderId;
        @JsonIgnore
        private Long gridId;
        private String categoryName;
        private String urgencyLevel;
        private String buildingName;
        private String elderName;
        @Sensitive(SensitiveType.ROOM_NO)
        private String roomNo;
        @Sensitive(SensitiveType.PHONE)
        private String phone;
        private String createdAt;

        @Override
        public Long getScopedElderId() {
            return elderId;
        }

        @Override
        public Long getScopedGridId() {
            return gridId;
        }
    }

    @Data
    public static class ReviewOrderItemVO implements ElderDataScoped {
        private Long orderId;
        private String orderNo;
        @JsonIgnore
        private Long elderId;
        @JsonIgnore
        private Long gridId;
        private String categoryName;
        private String buildingName;
        private String elderName;
        @Sensitive(SensitiveType.ROOM_NO)
        private String roomNo;
        private String riskReasons;
        private String reviewComment;
        private String createdAt;

        @Override
        public Long getScopedElderId() {
            return elderId;
        }

        @Override
        public Long getScopedGridId() {
            return gridId;
        }
    }

    @Data
    public static class FocusElderItemVO implements ElderDataScoped {
        private Long elderId;
        @JsonIgnore
        private Long gridId;
        private String name;
        private Integer age;
        private String buildingName;
        @Sensitive(SensitiveType.ROOM_NO)
        private String roomNo;
        @Sensitive(SensitiveType.PHONE)
        private String phone;
        private Integer isSolitary;
        private Integer disabilityLevel;
        private boolean noPhoneAccount;

        @Override
        public Long getScopedElderId() {
            return elderId;
        }

        @Override
        public Long getScopedGridId() {
            return gridId;
        }
    }
}
