package com.bory.hrm.smoke;

import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;

/**
 * 模拟 BoryMetaObjectHandler 的 String 变体填充（T6c 专用）：仅当字段为 null 时以
 * 用户名字符串（"smoke-admin"）填充 createBy/updateBy，与公共填充器语义一致。
 *
 * <p>目的：验证「String 用户名 → BIGINT 列」的交互在显式赋值缺位时必须以数据库层
 * 类型错误失败关闭（fail-closed），而不是静默写入。真实公共填充器的 Long 分支
 * 整改另行立项，不在此模拟。</p>
 */
@Component
public class SmokeAuditFiller implements MetaObjectHandler
{
    public static final String FILL_USERNAME = "smoke-admin";

    @Override
    public void insertFill(MetaObject metaObject)
    {
        this.strictInsertFill(metaObject, "createBy", String.class, FILL_USERNAME);
        this.strictInsertFill(metaObject, "updateBy", String.class, FILL_USERNAME);
    }

    @Override
    public void updateFill(MetaObject metaObject)
    {
        this.strictUpdateFill(metaObject, "updateBy", String.class, FILL_USERNAME);
    }
}
