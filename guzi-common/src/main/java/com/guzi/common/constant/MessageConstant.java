package com.guzi.common.constant;

/**
 * 全局提示信息常量类
 * 好处：所有报错文案统一管理，避免代码里到处散落硬编码字符串，后期改文案只需改一处。
 */
public class MessageConstant {

    private MessageConstant() {
        // 私有构造方法，防止别人误用 new MessageConstant()
    }

    public static final String SYSTEM_ERROR = "系统繁忙，请稍后再试";
    public static final String PARAM_ERROR = "请求参数不合法";
    public static final String UNAUTHORIZED = "请先登录后再操作";
    public static final String ACCOUNT_NOT_FOUND = "账号不存在";
    public static final String PASSWORD_ERROR = "账号或密码错误";
    public static final String ACCOUNT_DISABLED = "账号已被禁用，请联系管理员";
    public static final String USERNAME_EXISTS = "该账号已被注册，请换一个";
    public static final String ADDRESS_NOT_FOUND = "收货地址不存在或无权操作";
    public static final String FILE_UPLOAD_FAILED = "图片上传失败，请稍后重试";
    public static final String POOL_PRICE_BELOW_COST = "池内角色售价之和低于整盒成本价，禁止发布开团";
    public static final String BIND_RULE_NOT_SATISFIED = "未满足热捆冷配比规则，请补充勾选冷门角色";
}
