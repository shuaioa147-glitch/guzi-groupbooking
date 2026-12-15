package com.guzi.config;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.guzi.auth.PasswordUtil;
import com.guzi.mapper.AdminLeaderMapper;
import com.guzi.pojo.entity.AdminLeader;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * 项目启动初始化器
 * 作用：Spring Boot 启动完成后自动执行 run() 方法。
 * 检查 admin_leader 表是否存在默认超级管理员 "admin"，如果不存在则自动用 BCrypt 加密密码 "123456" 插入一条记录，
 * 省去手动计算 BCrypt 密文插入数据库的麻烦。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminDataInitializer implements CommandLineRunner {

    private final AdminLeaderMapper adminLeaderMapper;

    @Override
    public void run(String... args) {
        Long count = adminLeaderMapper.selectCount(
                new LambdaQueryWrapper<AdminLeader>().eq(AdminLeader::getUsername, "admin")
        );
        if (count == 0) {
            AdminLeader admin = new AdminLeader();
            admin.setUsername("admin");
            admin.setPassword(PasswordUtil.encode("123456"));
            admin.setNickname("超级团长");
            admin.setPhone("13800000000");
            admin.setRole("SUPER_ADMIN");
            admin.setStatus(1);
            adminLeaderMapper.insert(admin);
            log.info("已自动初始化默认团长账号 -> 账号: admin, 密码: 123456");
        }
    }
}
