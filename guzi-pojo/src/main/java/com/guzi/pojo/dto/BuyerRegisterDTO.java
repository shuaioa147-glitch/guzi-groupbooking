package com.guzi.pojo.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 买家注册请求入参 DTO
 */
@Data
@Schema(description = "买家注册参数")
public class BuyerRegisterDTO {

    @NotBlank(message = "账号不能为空")
    @Size(min = 3, max = 32, message = "账号长度需在 3~32 个字符之间")
    @Schema(description = "登录账号/手机号", example = "buyer01")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6~32 个字符之间")
    @Schema(description = "登录密码", example = "123456")
    private String password;

    @NotBlank(message = "圈名/昵称不能为空")
    @Schema(description = "买家圈名/CN", example = "小王吃谷中")
    private String nickname;
}
