package com.bory.eam.mold.service;

import com.bory.eam.mold.domain.dto.MoldComponentDTO;

/**
 * 模具组件档案服务（design §4.2.3）
 * <p>
 * component_code 模具内唯一（预检 + uk_mold_component 兜底）；status 只允许
 * NORMAL/REPLACED/DISABLED；current_life 不在入参内，新增归零、编辑不动。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldComponentService
{
    /**
     * 新增组件：编号模具内唯一，状态缺省 NORMAL，数量缺省 1，当前寿命归零。
     *
     * @return 新记录ID
     */
    Long insertComponent(Long moldId, MoldComponentDTO dto, String operator);

    /**
     * 编辑组件：编号唯一性排除自身；当前寿命保持不变。
     */
    void updateComponent(Long moldId, Long id, MoldComponentDTO dto, String operator);

    /**
     * 删除组件（物理删除，design §4.1）。
     */
    void deleteComponent(Long moldId, Long id);
}
