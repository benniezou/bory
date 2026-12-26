package com.bory.fms.asset.domain.dto;

import com.bory.fms.asset.domain.AssetServerDisk;
import com.bory.fms.asset.domain.AssetServerInfo;
import com.bory.fms.asset.domain.AssetServerNetwork;
import com.bory.fms.asset.domain.AssetServerService;
import java.io.Serializable;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public class AssetServerSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    @NotNull(message = "服务器台账参数不能为空")
    private AssetServerInfo server;
    private List<@Valid AssetServerDisk> disks;
    private List<@Valid AssetServerNetwork> networks;
    private List<@Valid AssetServerService> services;
    private String changeReason;
    private Long operatorId;

    public AssetServerInfo getServer() { return server; }
    public void setServer(AssetServerInfo server) { this.server = server; }
    public List<AssetServerDisk> getDisks() { return disks; }
    public void setDisks(List<AssetServerDisk> disks) { this.disks = disks; }
    public List<AssetServerNetwork> getNetworks() { return networks; }
    public void setNetworks(List<AssetServerNetwork> networks) { this.networks = networks; }
    public List<AssetServerService> getServices() { return services; }
    public void setServices(List<AssetServerService> services) { this.services = services; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
}
