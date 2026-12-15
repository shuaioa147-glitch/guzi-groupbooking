package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 板块一验收专用 VO (View Object)
 * VO 的含义：专门用来“封装后返回给前端展示”的数据对象，绝不直接暴露数据库 Entity。
 */
@Data
@Builder
@Schema(description = "系统健康检查返回视图")
public class HealthVO {

    @Schema(description = "系统名称")
    private String systemName;

    @Schema(description = "运行状态")
    private String status;

    @Schema(description = "服务器当前时间（用于验证全局日期格式化 yyyy-MM-dd HH:mm:ss）")
    private LocalDateTime serverTime;

    @Schema(description = "测试金额（用于验证 BigDecimal 精确序列化）")
    private BigDecimal sampleAmount;
}
