package com.bory.common.utils;

/**
 * 可置空字段的更新意图识别（DEF-019）
 *
 * MyBatis-Plus 的 {@code updateById} 只把非 null 字段写进 SET 子句，因此「把字段清空」
 * 这种操作无法表达；更隐蔽的是主数据 Service 普遍会在更新前调用 {@code normalizeBaseFields}
 * 把用户提交的空串 {@code trimToNull}，两层叠加后「清空备注」在前端提示成功、库里却没变。
 *
 * 本类只做一件事：在 normalize 之前记录调用方是否「显式提交了清空意图」，
 * 更新语句执行后再用 {@code LambdaUpdateWrapper.set(column, null)} 把字段真正置空。
 *
 * 三态约定（全项目统一）：
 * <ul>
 *   <li>{@code null}：未提交该字段，保持库中原值</li>
 *   <li>空串或纯空白：显式清空，落 NULL</li>
 *   <li>其他值：正常更新</li>
 * </ul>
 *
 * 之所以不把 {@code @TableField(updateStrategy = FieldStrategy.ALWAYS)} 加在实体字段上：
 * 项目里存在大量「{@code new Entity(); setId(); setStatus(); updateById()}」式的局部更新
 * （如状态变更、审批），字段级 ALWAYS 会让这些入口把未设置的字段一并写成 NULL。
 * 置空意图属于「这一次请求」而非「这个字段」，只能在语句级表达。
 *
 * @author bory
 */
public final class UpdateFieldUtils
{
    private UpdateFieldUtils()
    {
    }

    /**
     * 调用方是否显式提交了清空意图（空串或纯空白）。
     *
     * 必须在 trimToNull 之前调用：一旦被规范化成 null，就与「未提交」无法区分了。
     *
     * @param value 请求体中的原始值
     * @return true 表示调用方要求把这个字段清空
     */
    public static boolean isClearIntent(String value)
    {
        return value != null && value.trim().isEmpty();
    }
}
