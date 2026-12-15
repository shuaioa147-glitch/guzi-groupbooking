package com.guzi.pojo.vo.excel;

import cn.idev.excel.annotation.ExcelProperty;
import cn.idev.excel.annotation.write.style.ColumnWidth;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 【FastExcel 导出模型二】合箱打包配货单
 * 团长打印出来照单抓货装箱：每个包裹单号对应要装哪些跨月、跨团的谷子，彻底杜绝漏发错发！
 */
@Data
@Builder
@ColumnWidth(18)
public class ParcelPackingExcelVO {

    @ColumnWidth(24)
    @ExcelProperty("合箱包裹单号")
    private String parcelNo;

    @ExcelProperty("收件人姓名")
    private String receiverName;

    @ExcelProperty("收件人手机号")
    private String receiverPhone;

    @ColumnWidth(36)
    @ExcelProperty("收货地址")
    private String fullAddress;

    @ExcelProperty("本箱总件数")
    private Integer itemCount;

    @ExcelProperty("国内运费(元)")
    private BigDecimal shippingFee;

    @ColumnWidth(28)
    @ExcelProperty("所属拼团池")
    private String poolTitle;

    @ExcelProperty("待装角色名称")
    private String roleName;

    @ColumnWidth(24)
    @ExcelProperty("对应认领单号")
    private String claimNo;
}
