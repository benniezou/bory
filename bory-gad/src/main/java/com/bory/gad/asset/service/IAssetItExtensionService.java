package com.bory.gad.asset.service;

import java.util.List;

import com.bory.gad.asset.domain.AssetItComputer;
import com.bory.gad.asset.domain.AssetItInfoDevice;
import com.bory.gad.asset.domain.AssetItPortable;
import com.bory.gad.asset.domain.AssetServerInfo;
import com.bory.gad.asset.domain.AssetTransferLog;
import com.bory.gad.asset.domain.vo.ItServerDetailVO;

/**
 * IT 资产扩展档案与流转服务
 * <p>
 * 四类扩展表（信息设备/电脑/服务器/便携设备）按 asset_id 与主台账 1:1 挂载；
 * 流转登记在同事务内同步 asset_info 的状态、保管人、部门与存放地点（from 快照取库内当前值，
 * 不采信前端）；流转记录本身以 asset_transfer_log 为唯一台账。
 * </p>
 *
 * @author bory
 * @date 2026-12-06
 */
public interface IAssetItExtensionService
{
    /** 按主资产查询信息设备扩展 */
    AssetItInfoDevice getInfoDeviceByAssetId(Long assetId);

    /** 保存或更新信息设备扩展（一资产一行） */
    boolean saveOrUpdateInfoDevice(AssetItInfoDevice entity);

    /** 按主资产查询电脑扩展 */
    AssetItComputer getComputerByAssetId(Long assetId);

    /** 保存或更新电脑扩展（CPU 线程数未填时按核数*2 推导） */
    boolean saveOrUpdateComputer(AssetItComputer entity);

    /** 按主资产查询服务器扩展 */
    AssetServerInfo getServerByAssetId(Long assetId);

    /** 保存或更新服务器扩展（U 位区间冲突校验；档案主体为 asset_server_info） */
    boolean saveOrUpdateServer(AssetServerInfo entity);

    /** 按主资产查询服务器详情（主档 + 磁盘/网络/服务子表 + 配置历史，无档案时抛业务异常） */
    ItServerDetailVO getServerDetailByAssetId(Long assetId);

    /** 按主资产查询便携设备扩展 */
    AssetItPortable getPortableByAssetId(Long assetId);

    /** 保存或更新便携设备扩展（短期借用必须填写预计归还日） */
    boolean saveOrUpdatePortable(AssetItPortable entity);

    /**
     * 登记资产流转：动作驱动 asset_info 状态/归属迁移并落流转台账，同一事务。
     *
     * @return 已回填单号与快照的流转记录
     */
    AssetTransferLog executeTransfer(AssetTransferLog log);

    /** 按主资产查询流转轨迹（发生时间倒序） */
    List<AssetTransferLog> listTransferLogsByAssetId(Long assetId);
}
