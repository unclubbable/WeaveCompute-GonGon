package com.zhishuan.common.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 管理端接口权限。写在类或方法上；方法优先于类。
 * <ul>
 *   <li>{@code value}：访问所需权限（通常 menu:*），满足其一即可</li>
 *   <li>{@code writeBtn}：POST/PUT/DELETE/PATCH 时额外要求的按钮码；空则不校验写权限</li>
 * </ul>
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePerm {

    /** 读/访问所需权限码，满足其一即可 */
    String[] value() default {};

    /** 写操作额外按钮权限；空字符串表示写操作不额外校验 */
    String writeBtn() default "";
}
