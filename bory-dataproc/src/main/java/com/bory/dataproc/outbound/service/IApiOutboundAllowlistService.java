package com.bory.dataproc.outbound.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.dataproc.outbound.domain.ApiOutboundAllowlist;

import java.util.List;

/**
 * 外呼域名白名单（动态层）管理。
 *
 * <p>它同时是策略侧的 {@link com.bory.dataproc.outbound.policy.TenantAllowlistSource}：
 * 管理动作与判定读的是同一份数据与同一份缓存，避免「页面改了但判定还看另一处」这类两套真值。
 *
 * @author bory
 */
public interface IApiOutboundAllowlistService
{
    /** 列表（导出与内部批量用） */
    List<ApiOutboundAllowlist> selectAllowlistList(ApiOutboundAllowlist query);

    /** 分页列表：分页参数由控制层组装 */
    IPage<ApiOutboundAllowlist> selectAllowlistPage(Page<ApiOutboundAllowlist> page, ApiOutboundAllowlist query);

    ApiOutboundAllowlist selectAllowlistById(Long allowlistId);

    /** 已登记过的租户（管理页筛选下拉） */
    List<String> selectTenants();

    /**
     * 新增一条模式。
     *
     * @return 落库后的行（含雪花主键）
     */
    ApiOutboundAllowlist insertAllowlist(ApiOutboundAllowlist row, String operator);

    int updateAllowlist(ApiOutboundAllowlist row, String operator);

    /** 物理删除（不留软删行占唯一键），返回删除条数 */
    int deleteAllowlist(List<Long> allowlistIds, String operator);

    /** 本节点缓存立即失效（运维「刚改了怎么还没生效」的第一处置手段） */
    int refreshCache();
}
