package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guzi.auth.PasswordUtil;
import com.guzi.auth.StpLeaderUtil;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.AdminLeaderMapper;
import com.guzi.pojo.dto.LoginDTO;
import com.guzi.pojo.entity.AdminLeader;
import com.guzi.pojo.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 团长端（B 端）认证服务
 */
@Service
@RequiredArgsConstructor
public class AdminAuthService {

    private final AdminLeaderMapper adminLeaderMapper;

    /**
     * 团长登录：查库 -> 验状态 -> 验 BCrypt 密码 -> 签发团长端独立 JWT
     */
    public LoginVO login(LoginDTO dto) {
        AdminLeader leader = adminLeaderMapper.selectOne(
                new LambdaQueryWrapper<AdminLeader>().eq(AdminLeader::getUsername, dto.getUsername())
        );
        if (leader == null || !PasswordUtil.matches(dto.getPassword(), leader.getPassword())) {
            throw new BusinessException(MessageConstant.PASSWORD_ERROR);
        }
        if (Integer.valueOf(0).equals(leader.getStatus())) {
            throw new BusinessException(MessageConstant.ACCOUNT_DISABLED);
        }

        // 执行团长端登录，Sa-Token 自动生成独立 JWT 令牌
        StpLeaderUtil.login(leader.getId());

        return LoginVO.builder()
                .id(leader.getId())
                .username(leader.getUsername())
                .nickname(leader.getNickname())
                .role(leader.getRole())
                .tokenName(StpLeaderUtil.getTokenName())
                .tokenValue(StpLeaderUtil.getTokenValue())
                .build();
    }

    /**
     * 获取当前已登录团长的基本资料（绝不返回密码）
     */
    public LoginVO currentLeaderInfo() {
        Long leaderId = StpLeaderUtil.getLoginId();
        AdminLeader leader = adminLeaderMapper.selectById(leaderId);
        if (leader == null) {
            throw new BusinessException(MessageConstant.ACCOUNT_NOT_FOUND);
        }
        return LoginVO.builder()
                .id(leader.getId())
                .username(leader.getUsername())
                .nickname(leader.getNickname())
                .role(leader.getRole())
                .build();
    }
}
