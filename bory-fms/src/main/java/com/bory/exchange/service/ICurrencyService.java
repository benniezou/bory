package com.bory.exchange.service;

import java.util.List;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.exchange.domain.MdCurrency;

/**
 * 币种档案服务。
 * <p>
 * V1.0 币种集合固定为 17 种常用贸易币种，页面只开放启停、排序与备注维护；
 * 编码、名称等基础属性由初始化脚本负责，避免运行期改动破坏历史汇率口径。
 * </p>
 *
 * @author bory
 */
public interface ICurrencyService
{
    /** 启用币种（下拉与同步候选集），按 sort_order 升序 */
    List<MdCurrency> selectEnabledList();

    /** 币种档案分页 */
    IPage<MdCurrency> selectCurrencyPage(Page<MdCurrency> page, MdCurrency query);

    /** 按编码查询（含停用），不存在返回 null */
    MdCurrency selectByCode(String currencyCode);

    /** 按编码查询并要求存在 */
    MdCurrency requireByCode(String currencyCode);

    /**
     * 更新币种档案：只接受 status / sortOrder / remark，
     * 本位币 CNY 不允许停用。
     */
    void updateCurrency(MdCurrency currency);
}
