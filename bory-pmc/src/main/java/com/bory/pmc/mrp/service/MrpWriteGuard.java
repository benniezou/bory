package com.bory.pmc.mrp.service;

import com.bory.common.exception.ServiceException;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * MRP 写操作灰度闸门（M-01）
 * <p>
 * 上线初期先只读：查询、批次历史、对比、溯源全部开放；写入口按
 * {@link MrpCapability} 分位受控，观察无误后逐个打开。
 * </p>
 * <p>
 * 键位规则：{@code bory.mrp.write-enabled} 是总开关（默认 false）；
 * {@code bory.mrp.write.<capability>-enabled} 是某个能力的独立位，<b>缺省继承总开关</b>。
 * 之所以做成"缺省继承"而不是"默认 false"，是为了让 yml 里只留总开关时行为与单个布尔时代完全一致，
 * 分位只在运维显式登记时才生效。
 * </p>
 * <p>
 * 取值走 {@link Environment} 而不是构造期 {@code @Value}：四个键要在一次调用里按"是否配置过"回退，
 * 构造期固定下来会让 yml 之外的配置源（如命令行、profile 覆盖）读不到。
 * </p>
 *
 * @author bory
 * @date 2026-12-04
 */
@Component
public class MrpWriteGuard
{
    /** 总开关键；分位键缺省时的兜底值来源。 */
    public static final String MASTER_KEY = "bory.mrp.write-enabled";

    private final Environment environment;

    public MrpWriteGuard(Environment environment)
    {
        this.environment = environment;
    }

    /** 该写入口当前是否开放。 */
    public boolean isEnabled(MrpCapability capability)
    {
        boolean master = environment.getProperty(MASTER_KEY, Boolean.class, Boolean.FALSE);
        return environment.getProperty(capability.propertyKey(), Boolean.class, master);
    }

    /**
     * 写操作前置校验；灰度关闭时抛业务异常，并把要改的键名写进提示，
     * 免得运维只看到"灰度中"却不知道开哪一个。
     */
    public void check(MrpCapability capability)
    {
        if (!isEnabled(capability))
        {
            throw new ServiceException("MRP 写操作灰度中：" + capability.label() + "暂不可用"
                    + "（开放需设置 " + capability.propertyKey() + "=true，或总开关 " + MASTER_KEY + "=true）");
        }
    }
}
