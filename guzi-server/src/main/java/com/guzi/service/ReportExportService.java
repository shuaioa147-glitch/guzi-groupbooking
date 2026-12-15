package com.guzi.service;

import cn.idev.excel.FastExcel;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guzi.common.enums.FundStatusEnum;
import com.guzi.common.enums.ParcelStatusEnum;
import com.guzi.common.enums.PayBizTypeEnum;
import com.guzi.common.enums.PhysicalStatusEnum;
import com.guzi.common.enums.PoolStatusEnum;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.*;
import com.guzi.pojo.entity.*;
import com.guzi.pojo.vo.DashboardVO;
import com.guzi.pojo.vo.excel.ParcelPackingExcelVO;
import com.guzi.pojo.vo.excel.PoolReconcileExcelVO;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;

/**
 * FastExcel 双表导出 & 团长工作台经营数据看板服务（板块七）
 * 现代技术亮点：使用 FastExcel（EasyExcel 原班作者推出的 2026 新一代高性能流式 Excel 框架），
 * 告别原生 Apache POI 繁琐且易 OOM 的手写单元格代码！
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportExportService {

    private final GroupPoolMapper groupPoolMapper;
    private final ClaimItemMapper claimItemMapper;
    private final BuyerUserMapper buyerUserMapper;
    private final ShippingParcelMapper shippingParcelMapper;
    private final PaymentRecordMapper paymentRecordMapper;

    /**
     * 1. FastExcel 导出《整团财务对账表.xlsx》
     */
    public void exportPoolReconcileExcel(Long poolId, HttpServletResponse response) {
        GroupPool pool = groupPoolMapper.selectById(poolId);
        if (pool == null) {
            throw new BusinessException("拼团商品池不存在");
        }

        List<ClaimItem> claims = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getPoolId, poolId)
                        .orderByAsc(ClaimItem::getSkuId)
                        .orderByAsc(ClaimItem::getQueueRank)
        );

        // 批量查买家昵称，避免循环查库（消灭 N+1 问题）
        Set<Long> userIds = claims.stream().map(ClaimItem::getUserId).collect(Collectors.toSet());
        Map<Long, String> nicknameMap = userIds.isEmpty()
                ? Collections.emptyMap()
                : buyerUserMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(BuyerUser::getId, BuyerUser::getNickname, (a, b) -> a));

        List<PoolReconcileExcelVO> rows = claims.stream().map(item -> PoolReconcileExcelVO.builder()
                .claimNo(item.getClaimNo())
                .queueRank(item.getQueueRank())
                .roleName(item.getRoleName())
                .buyerId(item.getUserId())
                .buyerNickname(nicknameMap.getOrDefault(item.getUserId(), "未知买家"))
                .unitPrice(item.getUnitPrice())
                .depositAmount(item.getDepositAmount())
                .balanceAmount(item.getBalanceAmount())
                .fundStatusDesc(resolveFundDesc(item.getFundStatus()))
                .physicalStatusDesc(resolvePhysicalDesc(item.getPhysicalStatus()))
                .build()
        ).toList();

        writeExcelToResponse(response, "整团财务对账表-团" + poolId, "财务对账明细", PoolReconcileExcelVO.class, rows);
    }

    /**
     * 2. FastExcel 导出《合箱打包配货单.xlsx》（支持按包裹状态筛选，默认导出所有包裹或待打包包裹）
     */
    public void exportParcelPackingExcel(Integer parcelStatus, HttpServletResponse response) {
        List<ShippingParcel> parcels = shippingParcelMapper.selectList(
                new LambdaQueryWrapper<ShippingParcel>()
                        .eq(parcelStatus != null, ShippingParcel::getParcelStatus, parcelStatus)
                        .orderByAsc(ShippingParcel::getCreateTime)
        );

        List<ParcelPackingExcelVO> rows = new ArrayList<>();
        if (!parcels.isEmpty()) {
            List<Long> parcelIds = parcels.stream().map(ShippingParcel::getId).toList();
            List<ClaimItem> allItems = claimItemMapper.selectList(
                    new LambdaQueryWrapper<ClaimItem>().in(ClaimItem::getParcelId, parcelIds)
            );
            Map<Long, List<ClaimItem>> itemMap = allItems.stream()
                    .collect(Collectors.groupingBy(ClaimItem::getParcelId));

            // 将每个包裹展开成“一箱多行跨团明细”，团长打印出来逐行打勾抓货装箱！
            for (ShippingParcel parcel : parcels) {
                List<ClaimItem> items = itemMap.getOrDefault(parcel.getId(), Collections.emptyList());
                for (ClaimItem item : items) {
                    rows.add(ParcelPackingExcelVO.builder()
                            .parcelNo(parcel.getParcelNo())
                            .receiverName(parcel.getReceiverName())
                            .receiverPhone(parcel.getReceiverPhone())
                            .fullAddress(parcel.getFullAddress())
                            .itemCount(parcel.getItemCount())
                            .shippingFee(parcel.getShippingFee())
                            .poolTitle(item.getPoolTitle())
                            .roleName(item.getRoleName())
                            .claimNo(item.getClaimNo())
                            .build());
                }
            }
        }

        writeExcelToResponse(response, "合箱打包配货单", "配货抓货清单", ParcelPackingExcelVO.class, rows);
    }

    /**
     * 3. 团长工作台经营数据看板（核心经营指标 + ECharts 热门角色 Top10）
     */
    public DashboardVO getDashboardStats() {
        Long openingPools = groupPoolMapper.selectCount(
                new LambdaQueryWrapper<GroupPool>().eq(GroupPool::getPoolStatus, PoolStatusEnum.OPENING.getCode())
        );
        Long succeededPools = groupPoolMapper.selectCount(
                new LambdaQueryWrapper<GroupPool>().eq(GroupPool::getPoolStatus, PoolStatusEnum.SUCCEEDED.getCode())
        );
        Long waitPackParcels = shippingParcelMapper.selectCount(
                new LambdaQueryWrapper<ShippingParcel>().eq(ShippingParcel::getParcelStatus, ParcelStatusEnum.WAIT_PACK_SHIP.getCode())
        );
        Long totalBuyers = buyerUserMapper.selectCount(null);

        // 统计累计收款（DEPOSIT + BALANCE + SHIPPING）与累计退款（REFUND）
        List<PaymentRecord> successRecords = paymentRecordMapper.selectList(
                new LambdaQueryWrapper<PaymentRecord>().eq(PaymentRecord::getPayStatus, 1)
        );
        BigDecimal totalIncome = BigDecimal.ZERO;
        BigDecimal totalRefund = BigDecimal.ZERO;
        for (PaymentRecord record : successRecords) {
            if (PayBizTypeEnum.REFUND.getCode().equals(record.getBizType())) {
                totalRefund = totalRefund.add(record.getAmount());
            } else {
                totalIncome = totalIncome.add(record.getAmount());
            }
        }

        // 统计热门角色认领 Top10（过滤掉已超时释放和已退款的无效单），组装为 ECharts 等长 X/Y 轴列表
        List<ClaimItem> validClaims = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>().in(ClaimItem::getFundStatus,
                        FundStatusEnum.WAIT_DEPOSIT.getCode(),
                        FundStatusEnum.DEPOSIT_PAID.getCode(),
                        FundStatusEnum.FULLY_PAID.getCode())
        );
        Map<String, Long> roleCountMap = validClaims.stream()
                .collect(Collectors.groupingBy(ClaimItem::getRoleName, Collectors.counting()));

        List<Map.Entry<String, Long>> topEntries = roleCountMap.entrySet().stream()
                .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .limit(10)
                .toList();

        List<String> topRoleNames = topEntries.stream().map(Map.Entry::getKey).toList();
        List<Long> topRoleCounts = topEntries.stream().map(Map.Entry::getValue).toList();

        return DashboardVO.builder()
                .openingPoolCount(openingPools)
                .succeededPoolCount(succeededPools)
                .waitPackParcelCount(waitPackParcels)
                .totalBuyerCount(totalBuyers)
                .totalIncomeAmount(totalIncome)
                .totalRefundAmount(totalRefund)
                .topRoleNames(topRoleNames)
                .topRoleCounts(topRoleCounts)
                .build();
    }

    private <T> void writeExcelToResponse(HttpServletResponse response, String fileName, String sheetName,
                                          Class<T> headClass, List<T> data) {
        try {
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            String encodedName = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replaceAll("\\+", "%20");
            response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + encodedName + ".xlsx");

            // FastExcel 一行代码流式写出到浏览器下载流，极低内存占用！
            FastExcel.write(response.getOutputStream(), headClass)
                    .sheet(sheetName)
                    .doWrite(data);
        } catch (IOException ex) {
            log.error("FastExcel 导出失败: fileName={}", fileName, ex);
            throw new BusinessException("导出 Excel 报表失败，请稍后重试");
        }
    }

    private String resolveFundDesc(Integer code) {
        for (FundStatusEnum e : FundStatusEnum.values()) {
            if (e.getCode().equals(code)) return e.getDesc();
        }
        return "未知";
    }

    private String resolvePhysicalDesc(Integer code) {
        for (PhysicalStatusEnum e : PhysicalStatusEnum.values()) {
            if (e.getCode().equals(code)) return e.getDesc();
        }
        return "未知";
    }
}
