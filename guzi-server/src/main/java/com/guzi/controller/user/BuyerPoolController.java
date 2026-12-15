package com.guzi.controller.user;

import com.guzi.common.result.Result;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.vo.GroupPoolDetailVO;
import com.guzi.service.GroupPoolService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 买家端（C 端）：浏览拼团商品池接口（集成 Redis 缓存加速）
 */
@Tag(name = "08-买家端浏览拼团池（C端Redis缓存）")
@RestController
@RequestMapping("/user/pool")
@RequiredArgsConstructor
public class BuyerPoolController {

    private final GroupPoolService groupPoolService;

    @Operation(summary = "1. 查看所有正在排表中的拼团池")
    @GetMapping("/list")
    public Result<List<GroupPool>> listOpening() {
        return Result.success(groupPoolService.listOpeningPools());
    }

    @Operation(summary = "2. 查看拼团池详情（首次查库回写 Redis，再次查询直接命中缓存）")
    @GetMapping("/{poolId}")
    public Result<GroupPoolDetailVO> detail(@PathVariable Long poolId) {
        return Result.success(groupPoolService.getDetailWithCache(poolId));
    }
}
