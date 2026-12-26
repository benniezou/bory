package com.bory.eam.equipment.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.bory.fms.asset.domain.AssetCategory;
import com.bory.fms.asset.domain.AssetEquipmentInfo;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.eam.equipment.domain.EamEquipment;
import com.bory.eam.equipment.domain.dto.AssetImportQuery;
import com.bory.eam.equipment.domain.vo.AssetImportCandidateVO;
import com.bory.eam.equipment.domain.vo.AssetImportResultVO;
import com.bory.eam.equipment.domain.vo.EamEquipmentDetailVO;
import java.util.List;

/**
 * 设备档案服务。
 *
 * @author bory
 */
public interface IEamEquipmentService
{
    /**
     * 可引入资产：B 设备门类、未报废、未引入设备，可按关键字/分类子树过滤。
     *
     * @param query 查询条件
     * @return 候选资产列表
     */
    List<AssetImportCandidateVO> selectImportCandidates(AssetImportQuery query);

    /**
     * 批量从固定资产引入设备（一资产一设备，重复/报废/非 B 门类跳过）。
     *
     * @param assetIds 资产ID列表
     * @return 引入结果（成功数/跳过明细）
     */
    AssetImportResultVO importEquipments(List<Long> assetIds);

    /**
     * 构建设备档案快照（引入与单测共用；不含设备编号，编号由建档取号写入；
     * 设备类型按分类编码前缀推导，建档来源固定 ASSET_IMPORT）。
     *
     * @param asset     资产主表
     * @param category  资产分类（B 门类）
     * @param extension 设备扩展信息（可空）
     * @return 未落库的设备档案
     */
    EamEquipment buildSnapshot(AssetInfo asset, AssetCategory category, AssetEquipmentInfo extension);

    /**
     * 固定资产状态 → 设备状态映射（词表为字典 erp_eam_equipment_status）。
     *
     * @param assetStatus 资产状态
     * @return 设备状态
     */
    String mapStatus(String assetStatus);

    /**
     * 设备档案分页列表（行主表 md_equipment）。
     *
     * @param page  分页对象
     * @param query 查询条件（设备编号/设备名称/资产编号模糊，分类/状态/车间精确）
     * @return 分页结果；categoryId / categoryName / unit / assetValue 由来源资产现取
     */
    IPage<EamEquipment> selectEamEquipmentPage(Page<EamEquipment> page, EamEquipment query);

    /**
     * 设备档案详情（设备快照 + 来源资产）。
     *
     * @param id 设备ID
     * @return 详情，不存在返回 null
     */
    EamEquipmentDetailVO selectEamEquipmentDetail(Long id);

    /**
     * 按主键查询设备档案（跨模块只读端口）。
     *
     * @param id 设备ID
     * @return 设备档案，入参为空或不存在返回 null
     */
    EamEquipment selectEamEquipmentById(Long id);

    /**
     * 按设备编号查询设备档案（跨模块只读端口，入参去首尾空白后精确匹配）。
     *
     * @param equipCode 设备编号
     * @return 设备档案，入参为空或不存在返回 null
     */
    EamEquipment selectEamEquipmentByCode(String equipCode);

    /**
     * 编辑设备档案（资产来源字段只读，仅运营字段与备注可改；需提交 version）。
     *
     * @param equipment 编辑入参
     * @return 影响行数
     */
    int updateEamEquipment(EamEquipment equipment);

    /**
     * 删除设备档案（存在未完结维修工单时拒绝）。
     *
     * @param ids 设备ID数组
     * @return 影响行数
     */
    int deleteEamEquipmentByIds(Long[] ids);

    /**
     * 从来源资产刷新设备快照（运营字段保留）。
     *
     * @param id 设备ID
     * @return 提示文案（来源资产已报废需人工确认），无提示返回 null
     */
    String syncAssetSnapshot(Long id);
}
