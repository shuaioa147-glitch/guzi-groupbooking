package com.guzi.controller.admin;

import com.guzi.common.result.PageResult;
import com.guzi.common.result.Result;
import com.guzi.pojo.dto.GroupPoolCreateDTO;
import com.guzi.pojo.dto.RolePriceUpdateDTO;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.vo.GroupPoolDetailVO;
import com.guzi.service.GroupPoolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 团长端：拼团商品池与规则配置接口（B 端核心）
 */
@Tag(name = "06-团长端拼团商品池管理（B端）")
@RestController
@RequestMapping("/admin/pool")
@RequiredArgsConstructor
public class AdminGroupPoolController {

    private final GroupPoolService groupPoolService;

    @Operation(summary = "1. 创建拼团商品池草稿（整盒 + 名下角色SKU事务原子保存）")
    @PostMapping
    public Result<Long> createDraft(@Valid @RequestBody GroupPoolCreateDTO dto) {
        return Result.success(groupPoolService.createDraft(dto));
    }

    @Operation(summary = "2. 发布开团（自动执行防亏本校验 + 热捆冷校验 + 写审计日志）")
    @PostMapping("/{poolId}/publish")
    public Result<Void> publish(@PathVariable Long poolId) {
        groupPoolService.publishPool(poolId);
        return Result.success();
    }

    @Operation(summary = "3. 调整单个角色价格（自动重算防亏本 + 写审计日志）")
    @PutMapping("/{poolId}/sku/price")
    public Result<Void> updateRolePrice(@PathVariable Long poolId,
                                        @Valid @RequestBody RolePriceUpdateDTO dto) {
        groupPoolService.updateRolePrice(poolId, dto);
        return Result.success();
    }

    @Operation(summary = "4. 分页查询拼团商品池列表")
    @GetMapping("/page")
    public Result<PageResult<GroupPool>> page(
            @Parameter(description = "当前页码") @RequestParam(defaultValue = "1") int pageNum,
            @Parameter(description = "每页条数") @RequestParam(defaultValue = "10") int pageSize,
            @Parameter(description = "IP分类ID（可选）") @RequestParam(required = false) Long categoryId,
            @Parameter(description = "标题关键字（可选）") @RequestParam(required = false) String title,
            @Parameter(description = "池状态（可选）") @RequestParam(required = false) Integer poolStatus) {
        return Result.success(groupPoolService.pageQuery(pageNum, pageSize, categoryId, title, poolStatus));
    }

    @Operation(summary = "5. 查询拼团商品池详情（含全部角色SKU及盈亏测算）")
    @GetMapping("/{poolId}")
    public Result<GroupPoolDetailVO> detail(@PathVariable Long poolId) {
        return Result.success(groupPoolService.getDetail(poolId));
    }
}
