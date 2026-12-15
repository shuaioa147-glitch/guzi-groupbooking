package com.guzi.common.result;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serializable;

/**
 * 统一后端返回结果封装类
 * 为什么需要它？
 * 不管哪个接口返回数据，前端拿到的永远是固定格式：{ "code": 200, "msg": "ok", "data": ... }
 * 这样前端可以写一套统一的弹窗报错逻辑，不用每个页面单独判断。
 */
@Data
@Schema(description = "统一响应结果")
public class Result<T> implements Serializable {

    @Schema(description = "业务状态码：200成功，其他均为失败")
    private Integer code;

    @Schema(description = "提示信息")
    private String msg;

    @Schema(description = "真正返回给前端的业务数据")
    private T data;

    /**
     * 成功（不带数据，例如删除成功、修改成功）
     */
    public static <T> Result<T> success() {
        Result<T> result = new Result<>();
        result.code = 200;
        result.msg = "操作成功";
        return result;
    }

    /**
     * 成功（带业务数据，例如查询列表、查询详情）
     */
    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.code = 200;
        result.msg = "操作成功";
        result.data = data;
        return result;
    }

    /**
     * 失败（带错误原因，例如“定金已超时”“热角必须捆绑1个冷角”）
     */
    public static <T> Result<T> error(String msg) {
        Result<T> result = new Result<>();
        result.code = 500;
        result.msg = msg;
        return result;
    }

    /**
     * 失败（自定义状态码，例如 401 未登录、400 参数校验失败）
     */
    public static <T> Result<T> error(Integer code, String msg) {
        Result<T> result = new Result<>();
        result.code = code;
        result.msg = msg;
        return result;
    }
}
