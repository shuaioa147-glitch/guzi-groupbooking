package com.guzi.pojo.vo.excel;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.write.style.ColumnWidth;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 【FastExcel 导出模型一】整团财务对账表
 * 解决团长手工用 Excel 核对“谁买了哪个角色、调价多少、定金/尾款是否缴清”的痛点。
 */
@Data
@Builder
@ColumnWidth(18)
public class PoolReconcileExcelVO {

    @ColumnWidth(24)
    @ExcelProperty("认领单号")
    private String claimNo;

    @ExcelProperty("排表顺位")
    private Integer queueRank;

    @ExcelProperty("角色名称")
    private String roleName;

    @ExcelProperty("买家ID")
    private Long buyerId;

    @ExcelProperty("买家昵称(CN)")
    private String buyerNickname;

    @ExcelProperty("成交单价(元)")
    private BigDecimal unitPrice;

    @ExcelProperty("应付定金(元)")
    private BigDecimal depositAmount;

    @ExcelProperty("应付尾款(元)")
    private BigDecimal balanceAmount;

    @ColumnWidth(22)
    @ExcelProperty("资金轨状态")
    private String fundStatusDesc;

    @ColumnWidth(18)
    @ExcelProperty("物理轨状态")
    private String physicalStatusDesc;
}
