package com.bory.fms.asset.mapper;

import java.math.BigDecimal;
import java.util.List;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bory.fms.asset.domain.AssetInfo;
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
     * <p>唯一键 uk_asset_code (asset_code) 不区分 del_flag，
     * 若只查存活行会放行「复用已删编号」，到 insert 才抛 DuplicateKeyException 并把 SQL 原文泄给前端。</p>
     */
    long countByAssetCodeIncludeDeleted(@Param("assetCode") String assetCode);

    /**
     * 资产净值合计（统计卡片用）：只统计未删除资产并排除已报废。
     * <p>自定义 SQL 不会被逻辑删除插件改写，del_flag 条件必须显式书写；
     * 无数据时 SUM 返回 NULL，由调用方兜底为 0。</p>
     */
    BigDecimal sumNetValueExcludingScrapped();

    /**
     * 可引入设备的资产候选（EAM-02 端口查询）。
     * <p>资产与分类均存活、分类属 B 设备门类、资产未报废且未关联有效设备档案；
     * keyword 由调用方完成转义，categoryId 按自身或 category_path 子树过滤。</p>
     */
    List<AssetInfo> selectEquipmentImportCandidates(@Param("keyword") String keyword,
            @Param("categoryId") Long categoryId);
}
