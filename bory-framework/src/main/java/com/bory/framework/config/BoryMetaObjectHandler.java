package com.bory.framework.config;

import java.time.LocalDateTime;
import java.util.Date;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.bory.common.core.domain.entity.User;
import com.bory.common.utils.SecurityUtils;
import com.bory.common.utils.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 审计字段自动填充（文档 §7.2/§9）。
 *
 * 语义是「兜底」而不是「覆盖」：本仓现有 18 个 Mapper 的 service/controller 已经自己在写
 * createBy/gmtCreate（UserController:141、UserServiceImpl:522 等），
 * 这里再覆盖一次等于把「谁填的值」变成两个来源，排障时无法判断。
 * 所以四个字段都用 strict*：已有值一律保留，只在为空时补——
 * 效果是新写的 MP 单表 insert/update（不再手写 setCreateBy）自动带上操作人，旧语句行为不变。
 *
 * 时间用服务器时钟兜底，但**不抢已有值**：请求体里带 gmtCreate 时仍以请求体为准——这与改造前一致
 * （RuoYi 的 insertUser 一类的 XML 直接插 sysdate()，客户端本来就能指定），
 * 「审计时间只剩服务器一个来源」需要 forceFill，那会连带改掉批量导入里刻意保留原时间的路径，
 * 已登记为遗留风险，不在本轮做。
 *
 * 注意 strict* 只认实体上标了 @TableField(fill = ...) 的字段（见 MetaObjectHandler.strictFill 的
 * TableInfo 过滤），所以 BaseEntity 上的 fill 声明是这套填充的必要条件，不是装饰。
 *
 * @author bory
 */
@Component
public class BoryMetaObjectHandler implements MetaObjectHandler
{
    private static final Logger log = LoggerFactory.getLogger(BoryMetaObjectHandler.class);

    /**
     * 无登录态时的操作人（定时任务、DI 同步、启动期初始化）。
     * 文档 §9 要求显式系统操作人而不是留空：留 null 会让「谁改的」这一列在审计上等同于没记，
     * 且 create_by 是 NOT NULL 的表会直接插入失败。
     */
    public static final String SYSTEM_OPERATOR = "system";

    @Override
    public void insertFill(MetaObject metaObject)
    {
        Date now = new Date();
        LocalDateTime nowLdt = LocalDateTime.now();
        this.strictInsertFill(metaObject, "gmtCreate", Date.class, now);
        this.strictInsertFill(metaObject, "gmtModified", Date.class, now);
        // strictFill 按字段类型精确匹配，createTime/updateTime 的 Date 与 LocalDateTime 两种声明需分别填充
        this.strictInsertFill(metaObject, "createTime", Date.class, now);
        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, nowLdt);
        this.strictInsertFill(metaObject, "updateTime", Date.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, nowLdt);
        String operator = currentOperator();
        this.strictInsertFill(metaObject, "createBy", String.class, operator);
        this.strictInsertFill(metaObject, "updateBy", String.class, operator);
        this.strictInsertFill(metaObject, "updateByName", String.class, currentOperatorName());
    }

    @Override
    public void updateFill(MetaObject metaObject)
    {
        this.strictUpdateFill(metaObject, "gmtModified", Date.class, new Date());
        this.strictUpdateFill(metaObject, "updateTime", Date.class, new Date());
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
        this.strictUpdateFill(metaObject, "updateBy", String.class, currentOperator());
        this.strictUpdateFill(metaObject, "updateByName", String.class, currentOperatorName());
    }

    /**
     * 有登录用户取其用户名，否则回落系统操作人。
     * SecurityUtils.getUsername() 在未登录时抛 ServiceException（SecurityUtils.java:57-67），
     * 调度线程里没有 Authentication，这里必须吞掉——否则 quartz 每次触发任务写日志都会失败。
     */
    private String currentOperator()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录账号失败，审计字段操作人回退为 {}", SYSTEM_OPERATOR, e);
            return SYSTEM_OPERATOR;
        }
    }

    /**
     * 更新人姓名快照：优先中文名（User.cnName），回落登录名，再回落系统操作人。
     * 与 currentOperator 分开：create_by/update_by 是账号维度，update_by_name 是展示维度。
     * 只有标了 @TableField(fill = ...) 的实体字段才会被 strict* 填到（如资产模块 9 张表）。
     */
    private String currentOperatorName()
    {
        try
        {
            User user = SecurityUtils.getLoginUser().getUser();
            if (user != null && StringUtils.isNotEmpty(user.getCnName()))
            {
                return user.getCnName();
            }
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            log.warn("获取当前登录用户姓名失败，审计字段操作人姓名回退为 {}", SYSTEM_OPERATOR, e);
            return SYSTEM_OPERATOR;
        }
    }
}
