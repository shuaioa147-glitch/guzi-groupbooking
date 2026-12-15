package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.BuyerAddressMapper;
import com.guzi.pojo.dto.AddressSaveDTO;
import com.guzi.pojo.entity.BuyerAddress;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 买家收货地址簿服务
 * 关键设计：
 * 1. 所有操作必须强绑定当前登录买家 ID，防止越权修改或删除别人的地址；
 * 2. 设置默认地址必须加 @Transactional 事务，先取消该用户其他地址的默认标记，再把目标地址设为默认。
 */
@Service
@RequiredArgsConstructor
public class BuyerAddressService {

    private final BuyerAddressMapper buyerAddressMapper;

    /**
     * 新增收货地址
     */
    @Transactional(rollbackFor = Exception.class)
    public Long addAddress(AddressSaveDTO dto) {
        Long userId = StpBuyerUtil.getLoginId();

        // 如果本次勾选了“设为默认”，先把该用户之前的默认地址取消掉
        if (Integer.valueOf(1).equals(dto.getIsDefault())) {
            clearDefaultFlag(userId);
        }

        BuyerAddress address = new BuyerAddress();
        BeanUtils.copyProperties(dto, address);
        address.setUserId(userId);
        if (address.getIsDefault() == null) {
            address.setIsDefault(0);
        }
        buyerAddressMapper.insert(address);
        return address.getId();
    }

    /**
     * 查询当前买家的全部收货地址（默认地址排在最前面）
     */
    public List<BuyerAddress> listMyAddresses() {
        Long userId = StpBuyerUtil.getLoginId();
        return buyerAddressMapper.selectList(
                new LambdaQueryWrapper<BuyerAddress>()
                        .eq(BuyerAddress::getUserId, userId)
                        .orderByDesc(BuyerAddress::getIsDefault)
                        .orderByDesc(BuyerAddress::getUpdateTime)
        );
    }

    /**
     * 将指定地址设为默认地址
     */
    @Transactional(rollbackFor = Exception.class)
    public void setDefaultAddress(Long addressId) {
        Long userId = StpBuyerUtil.getLoginId();
        BuyerAddress existing = buyerAddressMapper.selectOne(
                new LambdaQueryWrapper<BuyerAddress>()
                        .eq(BuyerAddress::getId, addressId)
                        .eq(BuyerAddress::getUserId, userId)
        );
        if (existing == null) {
            throw new BusinessException(MessageConstant.ADDRESS_NOT_FOUND);
        }

        clearDefaultFlag(userId);

        BuyerAddress toUpdate = new BuyerAddress();
        toUpdate.setId(addressId);
        toUpdate.setIsDefault(1);
        buyerAddressMapper.updateById(toUpdate);
    }

    /**
     * 删除自己的收货地址（因为加了 @TableLogic，底层自动变成逻辑删除）
     */
    public void deleteAddress(Long addressId) {
        Long userId = StpBuyerUtil.getLoginId();
        int rows = buyerAddressMapper.delete(
                new LambdaQueryWrapper<BuyerAddress>()
                        .eq(BuyerAddress::getId, addressId)
                        .eq(BuyerAddress::getUserId, userId)
        );
        if (rows == 0) {
            throw new BusinessException(MessageConstant.ADDRESS_NOT_FOUND);
        }
    }

    private void clearDefaultFlag(Long userId) {
        buyerAddressMapper.update(null,
                new LambdaUpdateWrapper<BuyerAddress>()
                        .eq(BuyerAddress::getUserId, userId)
                        .eq(BuyerAddress::getIsDefault, 1)
                        .set(BuyerAddress::getIsDefault, 0)
        );
    }
}
