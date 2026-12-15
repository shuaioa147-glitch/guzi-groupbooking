package com.guzi.common.constant;

/**
 * Redis Key 命名规范常量类
 * 企业规范：统一采用 "业务前缀:模块:含义:唯一ID" 的冒号分层格式，
 * 在 Redis 可视化工具里会自动折叠成树状目录，清晰不冲突。
 */
public class RedisKeyConstant {

    private RedisKeyConstant() {}

    /**
     * 拼团商品池详情缓存 Key，例如：guzi:pool:info:1
     */
    public static final String POOL_DETAIL_PREFIX = "guzi:pool:info:";

    /**
     * 角色 SKU 排表顺位与候补队列（ZSET），例如：guzi:sku:queue:1
     * member = userId, score = 抢坑毫秒时间戳
     */
    public static final String SKU_QUEUE_PREFIX = "guzi:sku:queue:";
}
