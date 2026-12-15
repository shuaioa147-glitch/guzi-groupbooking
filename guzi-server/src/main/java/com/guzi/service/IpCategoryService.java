package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.GroupPoolMapper;
import com.guzi.mapper.IpCategoryMapper;
import com.guzi.pojo.dto.IpCategorySaveDTO;
import com.guzi.pojo.entity.GroupPool;
import com.guzi.pojo.entity.IpCategory;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * IP/作品分类管理服务
 */
@Service
@RequiredArgsConstructor
public class IpCategoryService {

    private final IpCategoryMapper ipCategoryMapper;
    private final GroupPoolMapper groupPoolMapper;

    public Long create(IpCategorySaveDTO dto) {
        Long exists = ipCategoryMapper.selectCount(
                new LambdaQueryWrapper<IpCategory>().eq(IpCategory::getName, dto.getName())
        );
        if (exists > 0) {
            throw new BusinessException("该 IP 分类名称已存在");
        }
        IpCategory category = new IpCategory();
        BeanUtils.copyProperties(dto, category);
        ipCategoryMapper.insert(category);
        return category.getId();
    }

    public List<IpCategory> listAll() {
        return ipCategoryMapper.selectList(
                new LambdaQueryWrapper<IpCategory>()
                        .orderByAsc(IpCategory::getSort)
                        .orderByDesc(IpCategory::getId)
        );
    }

    /**
     * 删除分类前做业务关联校验（类似苍穹外卖：分类下挂着拼团池时禁止删除）
     */
    public void delete(Long categoryId) {
        Long poolCount = groupPoolMapper.selectCount(
                new LambdaQueryWrapper<GroupPool>().eq(GroupPool::getCategoryId, categoryId)
        );
        if (poolCount > 0) {
            throw new BusinessException("该 IP 分类下仍有关联的拼团商品池，无法删除");
        }
        ipCategoryMapper.deleteById(categoryId);
    }
}
