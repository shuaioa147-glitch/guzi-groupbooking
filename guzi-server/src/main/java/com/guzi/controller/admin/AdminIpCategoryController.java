package com.guzi.controller.admin;

import com.guzi.common.result.Result;
import com.guzi.pojo.dto.IpCategorySaveDTO;
import com.guzi.pojo.entity.IpCategory;
import com.guzi.service.IpCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 团长端：IP/作品分类管理接口
 */
@Tag(name = "05-团长端IP分类管理（B端）")
@RestController
@RequestMapping("/admin/category")
@RequiredArgsConstructor
public class AdminIpCategoryController {

    private final IpCategoryService ipCategoryService;

    @Operation(summary = "新增 IP 分类")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody IpCategorySaveDTO dto) {
        return Result.success(ipCategoryService.create(dto));
    }

    @Operation(summary = "查询全部 IP 分类列表")
    @GetMapping("/list")
    public Result<List<IpCategory>> list() {
        return Result.success(ipCategoryService.listAll());
    }

    @Operation(summary = "删除 IP 分类（若有关联拼团池则拦截）")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        ipCategoryService.delete(id);
        return Result.success();
    }
}
