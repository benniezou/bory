package com.bory.asset.mapper;

import java.math.BigDecimal;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.toolkit.Constants;
import com.bory.asset.domain.AssetInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 资产主表 Mapper
 *
 * @author bory
 * @date 2026-12-02
 */
@Mapper
public interface AssetInfoMapper extends BaseMapper<AssetInfo>
{
    /**
     * 变更/报废前锁资产行，防止并发下重复扣减或重复处置。
     * <p>不过滤 del_flag：已逻辑删除行也会被锁定并返回，调用方必须自行校验 delFlag 与 assetStatus 后才能推进状态机。
     * 审计列另起别名回填：SELECT * 下 create_time/update_time 不会被自动映射到 BaseEntity 的 gmtCreate/gmtModified。</p>
     */
    AssetInfo selectByIdForUpdate(@Param("id") Long id);

    /**
     * 资产编号唯一性预检：含已逻辑删除的资产。
     * <p>唯一键 uk_asset_code (company_id, asset_code) 不区分 del_flag，
     * 若只查存活行会放行「复用已删编号」，到 insert 才抛 DuplicateKeyException 并把 SQL 原文泄给前端。</p>
     */
    long countByAssetCodeIncludeDeleted(@Param("assetCode") String assetCode);

    /**
     * 资产净值合计（统计卡片用）：只统计未删除资产并排除已报废。
     * <p>自定义 SQL 不会被逻辑删除插件改写，del_flag 与 company_id 条件由调用方显式写入 wrapper；
     * 无数据时 SUM 返回 NULL，由调用方兜底为 0。</p>
     */
    BigDecimal sumNetValueExcludingScrapped(@Param(Constants.WRAPPER) Wrapper<AssetInfo> wrapper);
}
