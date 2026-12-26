package com.bory.fms.asset.domain.vo;

import java.util.List;

import com.bory.fms.asset.domain.AssetInfo;
import com.bory.fms.asset.domain.AssetServerConfigHistory;
import com.bory.fms.asset.domain.AssetServerDisk;
import com.bory.fms.asset.domain.AssetServerInfo;
import com.bory.fms.asset.domain.AssetServerNetwork;
import com.bory.fms.asset.domain.AssetServerService;

/**
 * 服务器档案详情（IT 服务器页「详情」抽屉的一次性数据包）。
 * <p>
 * 主档走 asset_server_info（资产无关虚拟机 asset 为 null），子表按 server.id 挂载，
 * 配置历史沿用 asset_server_config_history（server_id → asset_server_info.id）。
 * </p>
 *
 * @author bory
 * @date 2026-12-09
 */
public class ItServerDetailVO
{
    /** 资产主档摘要（无固资卡时为 null） */
    private AssetInfo asset;

    /** 服务器主档（asset_server_info） */
    private AssetServerInfo server;

    private List<AssetServerDisk> disks;

    private List<AssetServerNetwork> networks;

    private List<AssetServerService> services;

    private List<AssetServerConfigHistory> configHistory;

    public AssetInfo getAsset()
    {
        return asset;
    }

    public void setAsset(AssetInfo asset)
    {
        this.asset = asset;
    }

    public AssetServerInfo getServer()
    {
        return server;
    }

    public void setServer(AssetServerInfo server)
    {
        this.server = server;
    }

    public List<AssetServerDisk> getDisks()
    {
        return disks;
    }

    public void setDisks(List<AssetServerDisk> disks)
    {
        this.disks = disks;
    }

    public List<AssetServerNetwork> getNetworks()
    {
        return networks;
    }

    public void setNetworks(List<AssetServerNetwork> networks)
    {
        this.networks = networks;
    }

    public List<AssetServerService> getServices()
    {
        return services;
    }

    public void setServices(List<AssetServerService> services)
    {
        this.services = services;
    }

    public List<AssetServerConfigHistory> getConfigHistory()
    {
        return configHistory;
    }

    public void setConfigHistory(List<AssetServerConfigHistory> configHistory)
    {
        this.configHistory = configHistory;
    }
}
