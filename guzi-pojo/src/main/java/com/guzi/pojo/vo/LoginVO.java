package com.guzi.pojo.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 登录成功返回视图 VO
 * 注意：绝不返回 password 字段！只返回前端展示信息和后续请求要携带的 Token。
 */
@Data
@Builder
@Schema(description = "登录成功返回信息")
public class LoginVO {

    @Schema(description = "用户ID")
    private Long id;

    @Schema(description = "账号")
    private String username;

    @Schema(description = "昵称")
    private String nickname;

    @Schema(description = "身份标识：LEADER / BUYER")
    private String role;

    @Schema(description = "请求头字段名（前端需放在 Header 里）")
    private String tokenName;

    @Schema(description = "JWT 令牌值")
    private String tokenValue;
}
