package org.example.mscai.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 业务方法上加此注解,AOP 切面会记录操作日志到 operation_logs 表。
 *
 * 用法:
 *   @Log(action = "DELETE", description = "删除工单 #{{#id}}")
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Log {

    /** 动作类型:CREATE / UPDATE / DELETE / LOGIN / LOGOUT ... */
    String action();

    /** 操作描述,支持 {{#paramName}} 占位符(从方法参数名取) */
    String description() default "";

    /** 是否记录方法参数,默认 false(防敏感信息泄漏) */
    boolean saveParams() default false;
}
