package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guzi.auth.PasswordUtil;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.BuyerUserMapper;
import com.guzi.pojo.dto.BuyerRegisterDTO;
import com.guzi.pojo.dto.LoginDTO;
import com.guzi.pojo.entity.BuyerUser;
import com.guzi.pojo.vo.LoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 买家端（C 端）注册与登录服务
 */
@Service
@RequiredArgsConstructor
public class BuyerAuthService {

    private final BuyerUserMapper buyerUserMapper;

    /**
     * 买家注册：检查重名 -> BCrypt 加密密码 -> 写入数据库（初始信用分 100）
     */
    public void register(BuyerRegisterDTO dto) {
        Long exists = buyerUserMapper.selectCount(
                new LambdaQueryWrapper<BuyerUser>().eq(BuyerUser::getUsername, dto.getUsername())
        );
        if (exists > 0) {
            throw new BusinessException(MessageConstant.USERNAME_EXISTS);
        }

        BuyerUser user = new BuyerUser();
        user.setUsername(dto.getUsername());
        user.setPassword(PasswordUtil.encode(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setCreditScore(100);
        user.setStatus(1);
        buyerUserMapper.insert(user);
    }

    /**
     * 买家登录：签发买家端独立 JWT（与团长端物理隔离）
     */
    public LoginVO login(LoginDTO dto) {
        BuyerUser user = buyerUserMapper.selectOne(
                new LambdaQueryWrapper<BuyerUser>().eq(BuyerUser::getUsername, dto.getUsername())
        );
        if (user == null || !PasswordUtil.matches(dto.getPassword(), user.getPassword())) {
            throw new BusinessException(MessageConstant.PASSWORD_ERROR);
        }
        if (Integer.valueOf(0).equals(user.getStatus())) {
            throw new BusinessException(MessageConstant.ACCOUNT_DISABLED);
        }

        StpBuyerUtil.login(user.getId());

        return LoginVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .role("BUYER")
                .tokenName(StpBuyerUtil.getTokenName())
                .tokenValue(StpBuyerUtil.getTokenValue())
                .build();
    }

    /**
     * 获取当前登录买家的资料
     */
    public LoginVO currentBuyerInfo() {
        Long buyerId = StpBuyerUtil.getLoginId();
        BuyerUser user = buyerUserMapper.selectById(buyerId);
        if (user == null) {
            throw new BusinessException(MessageConstant.ACCOUNT_NOT_FOUND);
        }
        return LoginVO.builder()
                .id(user.getId())
                .username(user.getUsername())
                .nickname(user.getNickname())
                .role("BUYER")
                .build();
    }
}
