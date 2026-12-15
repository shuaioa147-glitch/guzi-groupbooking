package com.guzi.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.guzi.aspect.AdminAuditLog;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.common.constant.MessageConstant;
import com.guzi.common.enums.FundStatusEnum;
import com.guzi.common.enums.ParcelStatusEnum;
import com.guzi.common.enums.PayBizTypeEnum;
import com.guzi.common.enums.PhysicalStatusEnum;
import com.guzi.common.exception.BusinessException;
import com.guzi.mapper.BuyerAddressMapper;
import com.guzi.mapper.ClaimItemMapper;
import com.guzi.mapper.ShippingParcelMapper;
import com.guzi.pojo.dto.ParcelCreateDTO;
import com.guzi.pojo.dto.ParcelShipDTO;
import com.guzi.pojo.entity.BuyerAddress;
import com.guzi.pojo.entity.ClaimItem;
import com.guzi.pojo.entity.PaymentRecord;
import com.guzi.pojo.entity.ShippingParcel;
import com.guzi.pojo.vo.ParcelDetailVO;
import com.guzi.pojo.vo.WarehouseItemVO;
import com.guzi.ws.GuziWebSocketServer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 个人虚拟仓与多对一合箱履约核心服务（板块六核心）
 * 架构精髓：
 * 1. 交易单(claim_item) 与 包裹单(shipping_parcel) 彻底解耦，通过 claim_item.parcel_id 实现多对一合箱；
 * 2. 合箱唯一交汇校验红线：必须同时满足 fund_status == 2(货款已结清) AND physical_status == 2(已到团长仓) AND parcel_id IS NULL；
 * 3. 数据库条件更新 + 影响行数严格校验，杜绝并发下把同一件谷子装进两个包裹！
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ParcelFulfillmentService {

    private final ClaimItemMapper claimItemMapper;
    private final BuyerAddressMapper buyerAddressMapper;
    private final ShippingParcelMapper shippingParcelMapper;
    private final PaymentService paymentService;

    /**
     * 1. 买家查看“我的个人云储物柜”（列出所有已到达团长家、尚未合箱的跨团谷子）
     */
    public List<WarehouseItemVO> listMyWarehouseItems() {
        Long userId = StpBuyerUtil.getLoginId();

        // 查出所有 physical_status == 2(已到团长仓) 且尚未合箱(parcel_id IS NULL)的明细
        List<ClaimItem> items = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getUserId, userId)
                        .eq(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.IN_WAREHOUSE.getCode())
                        .isNull(ClaimItem::getParcelId)
                        .orderByAsc(ClaimItem::getCreateTime)
        );

        return items.stream().map(item -> {
            boolean canMerge = FundStatusEnum.FULLY_PAID.getCode().equals(item.getFundStatus());
            String tip = canMerge
                    ? "已到团长仓且货款已结清，可直接勾选合箱发货"
                    : "货已到团长仓，但尚有尾款 " + item.getBalanceAmount() + " 元未补齐，请先补尾款后再合箱";
            return WarehouseItemVO.builder()
                    .claimItemId(item.getId())
                    .claimNo(item.getClaimNo())
                    .poolId(item.getPoolId())
                    .poolTitle(item.getPoolTitle())
                    .roleName(item.getRoleName())
                    .roleImage(item.getRoleImage())
                    .unitPrice(item.getUnitPrice())
                    .balanceAmount(item.getBalanceAmount())
                    .fundStatus(item.getFundStatus())
                    .physicalStatus(item.getPhysicalStatus())
                    .canMerge(canMerge)
                    .tip(tip)
                    .build();
        }).toList();
    }

    /**
     * 2. 买家勾选多件跨团谷子发起“多对一合箱”，生成 1 张合箱补邮包裹单
     */
    @Transactional(rollbackFor = Exception.class)
    public ParcelDetailVO createMergedParcel(ParcelCreateDTO dto) {
        Long userId = StpBuyerUtil.getLoginId();

        // Step 1：校验收货地址属于当前买家（现选当下真实地址，解决预售半年后搬家/放假地址失效问题）
        BuyerAddress address = buyerAddressMapper.selectOne(
                new LambdaQueryWrapper<BuyerAddress>()
                        .eq(BuyerAddress::getId, dto.getAddressId())
                        .eq(BuyerAddress::getUserId, userId)
        );
        if (address == null) {
            throw new BusinessException(MessageConstant.ADDRESS_NOT_FOUND);
        }

        // Step 2：去重并查出本次勾选的所有认领明细
        Set<Long> uniqueIds = new LinkedHashSet<>(dto.getClaimItemIds());
        List<ClaimItem> items = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>()
                        .eq(ClaimItem::getUserId, userId)
                        .in(ClaimItem::getId, uniqueIds)
        );
        if (items.size() != uniqueIds.size()) {
            throw new BusinessException("勾选的明细中包含不存在或不属于当前买家的记录");
        }

        // Step 3：【全系统唯一交汇校验红线】逐条检查：货款已结清(2) + 已到团长仓(2) + 未合箱(parcel_id IS NULL)
        for (ClaimItem item : items) {
            if (item.getParcelId() != null) {
                throw new BusinessException("[" + item.getRoleName() + "] 已经加入其他合箱包裹，请勿重复勾选");
            }
            if (!PhysicalStatusEnum.IN_WAREHOUSE.getCode().equals(item.getPhysicalStatus())) {
                throw new BusinessException("[" + item.getRoleName() + "] 尚未到达团长仓，暂不可合箱发货");
            }
            if (!FundStatusEnum.FULLY_PAID.getCode().equals(item.getFundStatus())) {
                throw new BusinessException(
                        "[" + item.getRoleName() + "] 虽已到仓，但尚有尾款 " + item.getBalanceAmount()
                                + " 元未补齐，禁止合箱发货！"
                );
            }
        }

        // Step 4：计算阶梯国内合并运费（首 5 件含以内 8.00 元，超出每件 +1.00 元，只付一次运费！）
        int totalCount = items.size();
        BigDecimal shippingFee = calculateShippingFee(totalCount);

        // Step 5：生成 1 张独立的合箱包裹单（冗余存入收货地址快照）
        ShippingParcel parcel = new ShippingParcel();
        parcel.setParcelNo("PCL" + System.currentTimeMillis() + (100 + new Random().nextInt(900)));
        parcel.setUserId(userId);
        parcel.setItemCount(totalCount);
        parcel.setShippingFee(shippingFee);
        parcel.setReceiverName(address.getReceiverName());
        parcel.setReceiverPhone(address.getReceiverPhone());
        parcel.setFullAddress(address.getProvince() + address.getCity() + address.getDistrict() + address.getDetailAddress());
        parcel.setParcelStatus(ParcelStatusEnum.WAIT_SHIPPING_FEE.getCode());
        shippingParcelMapper.insert(parcel);

        // Step 6：【并发防重合箱底线】数据库条件更新，把勾选的 N 条明细全部绑定到这 1 个包裹 ID 下
        int updated = claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .in(ClaimItem::getId, uniqueIds)
                        .eq(ClaimItem::getUserId, userId)
                        .eq(ClaimItem::getFundStatus, FundStatusEnum.FULLY_PAID.getCode())
                        .eq(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.IN_WAREHOUSE.getCode())
                        .isNull(ClaimItem::getParcelId)
                        .set(ClaimItem::getParcelId, parcel.getId())
                        .set(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.PACKED_WAIT_SHIP.getCode())
        );

        // 如果受影响行数不等于勾选件数，说明并发瞬间有某件已被其他请求占用 -> 抛异常触发整个事务回滚！
        if (updated != uniqueIds.size()) {
            throw new BusinessException("合箱失败：部分谷子状态已变化，请刷新储物柜后重试");
        }

        // 返回组装好的包裹详情
        items.forEach(i -> {
            i.setParcelId(parcel.getId());
            i.setPhysicalStatus(PhysicalStatusEnum.PACKED_WAIT_SHIP.getCode());
        });
        return buildParcelDetailVO(parcel, items);
    }

    /**
     * 3. 买家模拟支付合箱国内邮费（包裹状态：0待付邮费 -> 1待团长打包发货）
     */
    @Transactional(rollbackFor = Exception.class)
    public PaymentRecord payShippingFee(Long parcelId) {
        Long userId = StpBuyerUtil.getLoginId();
        ShippingParcel parcel = shippingParcelMapper.selectOne(
                new LambdaQueryWrapper<ShippingParcel>()
                        .eq(ShippingParcel::getId, parcelId)
                        .eq(ShippingParcel::getUserId, userId)
        );
        if (parcel == null) {
            throw new BusinessException("合箱包裹单不存在或无权操作");
        }

        int updated = shippingParcelMapper.update(null,
                new LambdaUpdateWrapper<ShippingParcel>()
                        .eq(ShippingParcel::getId, parcelId)
                        .eq(ShippingParcel::getUserId, userId)
                        .eq(ShippingParcel::getParcelStatus, ParcelStatusEnum.WAIT_SHIPPING_FEE.getCode())
                        .set(ShippingParcel::getParcelStatus, ParcelStatusEnum.WAIT_PACK_SHIP.getCode())
        );
        if (updated == 0) {
            throw new BusinessException("该包裹邮费已支付或状态异常，请勿重复支付");
        }

        PaymentRecord record = paymentService.recordPayment(userId, PayBizTypeEnum.SHIPPING.getCode(), parcelId, parcel.getShippingFee());

        // 通过 WebSocket 实时提醒在线团长后台：有新的合箱包裹待打包！
        String wsMsg = """
                {"type":"NEW_PARCEL_PAID","parcelId":"%s","parcelNo":"%s","itemCount":%d,"receiverName":"%s","message":"新合箱通知：包裹 %s（共 %d 件谷子）已补邮，请及时打包发货！"}
                """.formatted(
                parcel.getId(), parcel.getParcelNo(), parcel.getItemCount(),
                parcel.getReceiverName(), parcel.getParcelNo(), parcel.getItemCount()
        ).trim();
        GuziWebSocketServer.pushToAllLeaders(wsMsg);

        return record;
    }

    /**
     * 4. 买家查询自己的所有合箱包裹列表（含每个箱子里装的跨团谷子清单）
     */
    public List<ParcelDetailVO> listMyParcels() {
        Long userId = StpBuyerUtil.getLoginId();
        List<ShippingParcel> parcels = shippingParcelMapper.selectList(
                new LambdaQueryWrapper<ShippingParcel>()
                        .eq(ShippingParcel::getUserId, userId)
                        .orderByDesc(ShippingParcel::getCreateTime)
        );
        return batchAssembleParcelDetails(parcels);
    }

    /**
     * 5. 买家确认收货签收（包裹状态 2 -> 3，同步把箱内全部谷子物理状态推进为 5 已签收）
     */
    @Transactional(rollbackFor = Exception.class)
    public void signParcel(Long parcelId) {
        Long userId = StpBuyerUtil.getLoginId();
        int updated = shippingParcelMapper.update(null,
                new LambdaUpdateWrapper<ShippingParcel>()
                        .eq(ShippingParcel::getId, parcelId)
                        .eq(ShippingParcel::getUserId, userId)
                        .eq(ShippingParcel::getParcelStatus, ParcelStatusEnum.SHIPPED.getCode())
                        .set(ShippingParcel::getParcelStatus, ParcelStatusEnum.SIGNED.getCode())
        );
        if (updated == 0) {
            throw new BusinessException("仅[已发货]的包裹才能确认签收");
        }

        claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .eq(ClaimItem::getParcelId, parcelId)
                        .set(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.SIGNED.getCode())
        );
    }

    /**
     * 6. 团长端查询包裹列表（可按状态筛选，例如传 1 查所有待打包发货的箱子）
     */
    public List<ParcelDetailVO> listAdminParcels(Integer parcelStatus) {
        List<ShippingParcel> parcels = shippingParcelMapper.selectList(
                new LambdaQueryWrapper<ShippingParcel>()
                        .eq(parcelStatus != null, ShippingParcel::getParcelStatus, parcelStatus)
                        .orderByAsc(ShippingParcel::getCreateTime)
        );
        return batchAssembleParcelDetails(parcels);
    }

    /**
     * 7. 团长录入快递单号发货（包裹状态 1 -> 2，同步把箱内全部谷子物理状态推进为 4 已发货 + 写审计日志）
     */
    @AdminAuditLog(actionType = "SHIP_PARCEL")
    @Transactional(rollbackFor = Exception.class)
    public void shipParcel(Long parcelId, ParcelShipDTO dto) {
        int updated = shippingParcelMapper.update(null,
                new LambdaUpdateWrapper<ShippingParcel>()
                        .eq(ShippingParcel::getId, parcelId)
                        .eq(ShippingParcel::getParcelStatus, ParcelStatusEnum.WAIT_PACK_SHIP.getCode())
                        .set(ShippingParcel::getExpressCompany, dto.getExpressCompany())
                        .set(ShippingParcel::getTrackingNo, dto.getTrackingNo())
                        .set(ShippingParcel::getParcelStatus, ParcelStatusEnum.SHIPPED.getCode())
                        .set(ShippingParcel::getShipTime, LocalDateTime.now())
        );
        if (updated == 0) {
            throw new BusinessException("发货失败：包裹不存在或尚未支付邮费");
        }

        // 批量把该包裹下关联的跨团谷子明细全部改为“已发货(4)”
        claimItemMapper.update(null,
                new LambdaUpdateWrapper<ClaimItem>()
                        .eq(ClaimItem::getParcelId, parcelId)
                        .set(ClaimItem::getPhysicalStatus, PhysicalStatusEnum.SHIPPED.getCode())
        );
    }

    /**
     * 阶梯运费计算：首 5 件（含）8.00 元，超出部分每件 +1.00 元
     */
    private BigDecimal calculateShippingFee(int itemCount) {
        BigDecimal baseFee = new BigDecimal("8.00");
        if (itemCount <= 5) {
            return baseFee;
        }
        BigDecimal extraFee = BigDecimal.valueOf(itemCount - 5L);
        return baseFee.add(extraFee);
    }

    /**
     * 批量组装包裹与名下谷子明细（用一次 IN 查询避免 N+1 查库性能问题！）
     */
    private List<ParcelDetailVO> batchAssembleParcelDetails(List<ShippingParcel> parcels) {
        if (parcels.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> parcelIds = parcels.stream().map(ShippingParcel::getId).toList();
        List<ClaimItem> allItems = claimItemMapper.selectList(
                new LambdaQueryWrapper<ClaimItem>().in(ClaimItem::getParcelId, parcelIds)
        );
        Map<Long, List<ClaimItem>> itemMap = allItems.stream()
                .collect(Collectors.groupingBy(ClaimItem::getParcelId));

        return parcels.stream()
                .map(p -> buildParcelDetailVO(p, itemMap.getOrDefault(p.getId(), Collections.emptyList())))
                .toList();
    }

    private ParcelDetailVO buildParcelDetailVO(ShippingParcel parcel, List<ClaimItem> items) {
        ParcelDetailVO vo = new ParcelDetailVO();
        BeanUtils.copyProperties(parcel, vo);
        vo.setItems(items);
        return vo;
    }
}
