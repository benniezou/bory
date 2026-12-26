package com.bory.fms.asset.domain.dto;

import com.bory.fms.asset.domain.AssetComputerInfo;
import java.io.Serializable;
import jakarta.validation.constraints.NotNull;

public class AssetComputerSaveDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    @NotNull(message = "电脑台账参数不能为空")
    private AssetComputerInfo computer;
    private String changeReason;
    private Long operatorId;

    public AssetComputerInfo getComputer() { return computer; }
    public void setComputer(AssetComputerInfo computer) { this.computer = computer; }
    public String getChangeReason() { return changeReason; }
    public void setChangeReason(String changeReason) { this.changeReason = changeReason; }
    public Long getOperatorId() { return operatorId; }
    public void setOperatorId(Long operatorId) { this.operatorId = operatorId; }
}
