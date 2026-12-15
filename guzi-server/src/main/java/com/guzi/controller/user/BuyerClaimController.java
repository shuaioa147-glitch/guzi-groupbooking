package com.guzi.controller.user;

import com.guzi.common.result.Result;
import com.guzi.pojo.dto.ClaimSubmitDTO;
import com.guzi.pojo.entity.ClaimItem;
import com.guzi.pojo.vo.ClaimResultItemVO;
import com.guzi.pojo.vo.SkuQueueVO;
import com.guzi.service.ClaimService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 买家端（C 端）：高并发抢坑排表与候补队列接口（Redis ZSET + Lua）
 */
@Tag(name = "09-买家端抢坑排表与候补队列（C端核心）")
@RestController
@RequestMapping("/user/claim")
@RequiredArgsConstructor
public class BuyerClaimController {

    private final ClaimService claimService;

    @Operation(summary = "1. 提交抢坑排表（校验热捆冷 + Redis Lua原子排顺位 + 正式/候补分流）")
    @PostMapping("/submit")
    public Result<List<ClaimResultItemVO>> submit(@Valid @RequestBody ClaimSubmitDTO dto) {
        return Result.success(claimService.submitClaim(dto));
    }

    @Operation(summary = "2. 查看某角色的实时排表顺位榜与候补名单（直读 Redis ZSET）")
    @GetMapping("/queue/{skuId}")
    public Result<SkuQueueVO> queue(@PathVariable Long skuId) {
        return Result.success(claimService.getSkuQueue(skuId));
    }

    @Operation(summary = "3. 查看我的认领明细（查看双轨状态与定金截止倒计时）")
    @GetMapping("/my")
    public Result<List<ClaimItem>> myClaims() {
        return Result.success(claimService.listMyClaims());
    }
}
