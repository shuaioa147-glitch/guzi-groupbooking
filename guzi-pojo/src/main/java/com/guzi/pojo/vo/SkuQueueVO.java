package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 单个角色的实时排表顺位榜单（直接读取 Redis ZSET）
 */
@Data
@Builder
@Schema(description = "角色实时排表顺位与候补榜单")
public class SkuQueueVO {

    @Schema(description = "角色 SKU ID")
    private Long skuId;

    @Schema(description = "角色名称")
    private String roleName;

    @Schema(description = "总正式坑位数")
    private Integer totalSlots;

    @Schema(description = "正式坑位买家ID列表（按毫秒顺位排序）")
    private List<String> officialQueue;

    @Schema(description = "候补队列买家ID列表（若前序跑单则按此顺序递补）")
    private List<String> waitlistQueue;
}
