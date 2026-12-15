package com.guzi.common.result;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 统一分页返回封装类
 * 无论哪个列表分页，前端拿到的都是固定结构：{ "total": 100, "records": [...] }
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "统一分页结果")
public class PageResult<T> implements Serializable {

    @Schema(description = "总记录数")
    private Long total;

    @Schema(description = "当前页数据列表")
    private List<T> records;
}
