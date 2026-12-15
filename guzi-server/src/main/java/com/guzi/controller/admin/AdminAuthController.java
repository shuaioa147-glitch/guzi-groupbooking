package com.guzi.controller.admin;

import com.guzi.auth.StpLeaderUtil;
import com.guzi.common.result.Result;
import com.guzi.pojo.dto.LoginDTO;
import com.guzi.pojo.vo.LoginVO;
import com.guzi.service.AdminAuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/**
 * 团长端（B 端）认证接口
 */
@Tag(name = "01-团长端认证（B端）")
@RestController
@RequestMapping("/admin/auth")
@RequiredArgsConstructor
public class AdminAuthController {

    private final AdminAuthService adminAuthService;

    @Operation(summary = "团长登录（默认账号 admin / 123456）")
    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto) {
        return Result.success(adminAuthService.login(dto));
    }

    @Operation(summary = "获取当前登录团长信息（需携带团长 Token）")
    @GetMapping("/info")
    public Result<LoginVO> info() {
        return Result.success(adminAuthService.currentLeaderInfo());
    }

    @Operation(summary = "团长退出登录")
    @PostMapping("/logout")
    public Result<Void> logout() {
        StpLeaderUtil.logout();
        return Result.success();
    }
}
