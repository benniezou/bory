package com.bory.common.utils;

import com.bory.common.constant.HttpStatus;
import com.bory.common.exception.ServiceException;

/**
 * 乐观锁冲突的服务层判定（DEF-005）
 *
 * <p>MyBatis-Plus 的 {@code OptimisticLockerInnerInterceptor} 在版本不匹配时<b>不抛异常</b>：
 * 它只把 {@code AND version = 原值} 拼进 WHERE，UPDATE 影响 0 行就结束了。因此「冲突」
 * 在 Java 侧的唯一表现就是 {@code updateById} 返回 0，如果调用方不看返回值，
 * 前端仍会收到成功——和 DEF-019 一样属于「提示成功、库里没变」。</p>
 *
 * <p>本类把这两种情况翻译成调用方能看懂的业务异常（HTTP 语义码 409）：</p>
 * <ul>
 *   <li>{@link #requireVersion}：编辑保存必须带版本号。拦的是「前端漏传 version」，
 *       这种情况拦截器会跳过乐观锁，直接退化成无保护的整行覆盖，比冲突更危险</li>
 *   <li>{@link #checkUpdated}：0 行意味着版本已被别人推进，或记录已被删除</li>
 * </ul>
 *
 * <p>注意两点边界：</p>
 * <ol>
 *   <li>不要把 {@code OptimisticLockerInnerInterceptor.setException} 当成本类的替代：
 *       那个钩子只在「实体 version 为 null」时抛，而项目里大量
 *       {@code new Entity(); setId(); setStatus(); updateById()} 的局部更新正是 version 为 null，
 *       全局开启会让所有状态流转集体失败</li>
 *   <li>0 行判定依赖 MySQL 返回「匹配行数」而非「变更行数」。JDBC 未设置
 *       {@code useAffectedRows=true} 时 Connector/J 默认返回匹配行数，
 *       所以「内容没改也算成功」；若哪天显式打开了该参数，这里会误报冲突</li>
 * </ol>
 *
 * @author bory
 */
public final class OptimisticLockUtils
{
    private OptimisticLockUtils()
    {
    }

    /**
     * 编辑保存前校验版本号已提交。
     *
     * @param version     请求体中的版本号
     * @param entityLabel 业务名称，用于拼提示（如「采购订单」）
     */
    public static void requireVersion(Integer version, String entityLabel)
    {
        if (version == null)
        {
            throw new ServiceException(
                    String.format("请求缺少%s的版本号，请刷新页面后重试", entityLabel), HttpStatus.CONFLICT);
        }
    }

    /**
     * 校验按版本号更新的结果行数。
     *
     * @param rows        受影响（匹配）行数
     * @param entityLabel 业务名称，用于拼提示（如「采购订单」）
     */
    public static void checkUpdated(int rows, String entityLabel)
    {
        if (rows <= 0)
        {
            throw new ServiceException(
                    String.format("%s已被他人修改或删除，请刷新后重试", entityLabel), HttpStatus.CONFLICT);
        }
    }
}
