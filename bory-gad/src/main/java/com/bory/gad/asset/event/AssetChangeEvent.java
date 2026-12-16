package com.bory.gad.asset.event;

/**
 * 资产变更领域事件。
 * <p>
 * 由资产模块在调拨、保管人/地点变更、报废等动作提交时发布，设备模块通过 {@code @EventListener}
 * 同步消费（同一事务）。事件只携带最小标识，消费方需要更多快照时自行回查。
 * </p>
 * <p>
 * 现有消费者：{@code com.bory.gad.eam.listener.AssetScrapEquipmentListener}，只处理
 * {@link #TYPE_SCRAP}（设备随之置 SCRAPPED）。变更单类型原值目前<b>无人消费</b>——
 * 设备侧的车间/产线/责任人是运营可编辑字段，覆盖策略未定，见该监听器的类注释。
 * </p>
 *
 * @author bory
 */
public class AssetChangeEvent
{
    /** 报废事件类型：设备模块据此将关联设备置为 SCRAPPED */
    public static final String TYPE_SCRAP = "SCRAP";

    /** 资产ID */
    private final Long assetId;

    /** 变更类型：变更单类型原值或 SCRAP */
    private final String changeType;

    public AssetChangeEvent(Long assetId, String changeType)
    {
        this.assetId = assetId;
        this.changeType = changeType;
    }

    public Long getAssetId() { return assetId; }

    public String getChangeType() { return changeType; }
}
