package com.bory.fms.asset.domain.vo;

import java.util.List;

import com.bory.fms.asset.domain.AssetCameraInfo;
import com.bory.fms.asset.domain.AssetComputerInfo;
import com.bory.fms.asset.domain.AssetEquipmentInfo;
import com.bory.fms.asset.domain.AssetEquipmentProductRelation;
import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.domain.AssetPurchaseRelation;
import com.bory.fms.asset.domain.AssetServerInfo;

/**
 * 资产详情视图（design §6：主档 + 扩展 + 采购关联 + 可生产产品）
 * <p>
 * 四个扩展对象按资产大类只填命中的那一个，其余保持 null；
 * products 仅设备类资产可能非空。
 * </p>
 *
 * @author bory
 * @date 2026-12-02
 */
public class AssetInfoDetailVO
{
    /** 资产主档 */
    private AssetInfo asset;

    /** 设备扩展（资产大类 EQUIPMENT 时填充） */
    private AssetEquipmentInfo equipment;

    /** 电脑扩展（资产大类 COMPUTER 时填充） */
    private AssetComputerInfo computer;

    /** 服务器扩展（资产大类 SERVER 时填充） */
    private AssetServerInfo server;

    /** 监控扩展（资产大类 CAMERA 时填充） */
    private AssetCameraInfo camera;

    /** 采购关联 */
    private AssetPurchaseRelation purchaseRelation;

    /** 设备可生产产品 */
    private List<AssetEquipmentProductRelation> products;

    public AssetInfo getAsset() { return asset; }
    public void setAsset(AssetInfo asset) { this.asset = asset; }

    public AssetEquipmentInfo getEquipment() { return equipment; }
    public void setEquipment(AssetEquipmentInfo equipment) { this.equipment = equipment; }

    public AssetComputerInfo getComputer() { return computer; }
    public void setComputer(AssetComputerInfo computer) { this.computer = computer; }

    public AssetServerInfo getServer() { return server; }
    public void setServer(AssetServerInfo server) { this.server = server; }

    public AssetCameraInfo getCamera() { return camera; }
    public void setCamera(AssetCameraInfo camera) { this.camera = camera; }

    public AssetPurchaseRelation getPurchaseRelation() { return purchaseRelation; }
    public void setPurchaseRelation(AssetPurchaseRelation purchaseRelation) { this.purchaseRelation = purchaseRelation; }

    public List<AssetEquipmentProductRelation> getProducts() { return products; }
    public void setProducts(List<AssetEquipmentProductRelation> products) { this.products = products; }
}
