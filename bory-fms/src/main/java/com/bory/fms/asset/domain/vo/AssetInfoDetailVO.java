package com.bory.fms.asset.domain.vo;

import com.bory.fms.asset.domain.AssetCameraInfo;
import com.bory.fms.asset.domain.AssetComputerInfo;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.domain.AssetPurchaseRelation;
import com.bory.fms.asset.domain.AssetServerInfo;

/**
 * 资产详情视图（design §6：主档 + 分类扩展 + 采购关联）
 * <p>
 * 三个扩展对象按资产大类只填命中的那一个，其余保持 null；
 * 设备技术档案由 EAM 设备档案维护，详情不再返回旧设备扩展/可生产产品。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInfoDetailVO
{
    /** 资产主档 */
    private AssetInfo asset;

    /** 电脑扩展（资产大类 COMPUTER 时填充） */
    private AssetComputerInfo computer;

    /** 服务器扩展（资产大类 SERVER 时填充） */
    private AssetServerInfo server;

    /** 监控扩展（资产大类 CAMERA 时填充） */
    private AssetCameraInfo camera;

    /** 采购关联 */
    private AssetPurchaseRelation purchaseRelation;

    public AssetInfo getAsset() { return asset; }
    public void setAsset(AssetInfo asset) { this.asset = asset; }

    public AssetComputerInfo getComputer() { return computer; }
    public void setComputer(AssetComputerInfo computer) { this.computer = computer; }

    public AssetServerInfo getServer() { return server; }
    public void setServer(AssetServerInfo server) { this.server = server; }

    public AssetCameraInfo getCamera() { return camera; }
    public void setCamera(AssetCameraInfo camera) { this.camera = camera; }

    public AssetPurchaseRelation getPurchaseRelation() { return purchaseRelation; }
    public void setPurchaseRelation(AssetPurchaseRelation purchaseRelation) { this.purchaseRelation = purchaseRelation; }
}
