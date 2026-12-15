package com.guzi.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.router.SaRouter;
import com.guzi.auth.StpBuyerUtil;
import com.guzi.auth.StpLeaderUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 双端路由拦截器配置类
 * 底层逻辑：所有进入后端的 HTTP 请求，都会先经过这道“安检门”。
 * 1. 访问 /admin/** -> 必须出示有效的“团长端 Token”（登录接口除外）
 * 2. 访问 /user/**  -> 必须出示有效的“买家端 Token”（登录和注册接口除外）
 * 3. 访问 /common/upload -> 团长或买家任意一端登录即可上传图片
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handler -> {
            // 规则 1：拦截所有团长端接口，放行登录接口
            SaRouter.match("/admin/**")
                    .notMatch("/admin/auth/login")
                    .check(r -> StpLeaderUtil.checkLogin());

            // 规则 2：拦截所有买家端接口，放行登录和注册接口
            SaRouter.match("/user/**")
                    .notMatch("/user/auth/login", "/user/auth/register")
                    .check(r -> StpBuyerUtil.checkLogin());

            // 规则 3：公共文件上传接口，要求团长或买家至少有一端已登录
            SaRouter.match("/common/upload")
                    .check(r -> {
                        if (!StpLeaderUtil.isLogin() && !StpBuyerUtil.isLogin()) {
                            StpBuyerUtil.checkLogin(); // 触发 NotLoginException -> 返回 401
                        }
                    });
        })).addPathPatterns("/admin/**", "/user/**", "/common/**");
    }
}
