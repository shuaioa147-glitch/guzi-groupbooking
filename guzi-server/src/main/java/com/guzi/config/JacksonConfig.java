package com.guzi.config;

import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateDeserializer;
import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Jackson 全局 JSON 序列化配置类
 * 解决后端返回 JSON 给前端时的三大经典坑：
 * 1. LocalDateTime 默认变成 [2026,12,11,20,30,0] 数组 -> 统一转成 "2026-12-11 20:30:00"
 * 2. 雪花算法生成的 19 位 Long 型 ID 传到前端 JS 会丢失精度 -> 统一转成 String 字符串
 * 3. BigDecimal 金额保持精确数值输出，避免浮点精度误差
 */
@Configuration
public class JacksonConfig {

    private static final String DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";
    private static final String DATE_PATTERN = "yyyy-MM-dd";

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jackson2ObjectMapperBuilderCustomizer() {
        return builder -> {
            DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern(DATE_TIME_PATTERN);
            DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern(DATE_PATTERN);

            // 日期时间序列化与反序列化
            builder.serializerByType(LocalDateTime.class, new LocalDateTimeSerializer(dateTimeFormatter));
            builder.deserializerByType(LocalDateTime.class, new LocalDateTimeDeserializer(dateTimeFormatter));
            builder.serializerByType(LocalDate.class, new LocalDateSerializer(dateFormatter));
            builder.deserializerByType(LocalDate.class, new LocalDateDeserializer(dateFormatter));

            // Long 转 String，防止前端 JavaScript 超过 16 位数字精度丢失
            builder.serializerByType(Long.class, ToStringSerializer.instance);
            // BigDecimal 转 String，彻底防止前端 JS 解析大金额/小数位时出现精度偏差
            builder.serializerByType(BigDecimal.class, ToStringSerializer.instance);
        };
    }
}
