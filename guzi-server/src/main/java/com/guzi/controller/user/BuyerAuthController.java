package com.guzi.controller.user;

import com.guzi.auth.StpBuyerUtil;
import com.guzi.common.result.Result;
import com.guzi.pojo.dto.BuyerRegisterDTO;
import com.guzi.pojo.dto.LoginDTO;
import com.guzi.pojo.vo.LoginVO;
import com.guzi.service.BuyerAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 买家端（C 端）注册与认证接口
 */
@Tag(name = "02-买家端认证（C端）")
@RestController
@RequestMapping("/user/auth")
@RequiredArgsConstructor
public class BuyerAuthController {

    private final BuyerAuthService buyerAuthService;

    @Operation(summary = "买家注册")
    @PostMapping("/register")
    public Result<Void> register(@Valid @RequestBody BuyerRegisterDTO dto) {
        buyerAuthService.register(dto);
        return Result.success();
    }

    @Operation(summary = "买家登录")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(buyerAuthService.login(dto));
    }

    @Operation(summary = "获取当前登录买家信息（需携带买家 Token）")
    @GetMapping("/info")
    public Result<LoginVO> info() {
        return Result.success(buyerAuthService.currentBuyerInfo());
    }

    @Operation(summary = "买家退出登录")
    @PostMapping("/logout")
    public Result<Void> logout() {
        StpBuyerUtil.logout();
        return Result.success();
    }
}
