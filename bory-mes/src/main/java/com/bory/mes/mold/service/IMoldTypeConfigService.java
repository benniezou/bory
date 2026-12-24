package com.bory.mes.mold.service;

import java.util.List;

import com.bory.mes.mold.domain.MoldTypeConfig;
import com.bory.mes.mold.domain.vo.MoldTypeOptionVO;

/**
 * 模具类型配置服务。
 *
 * @author bory
 * @date 2026-12-05
 */
public interface IMoldTypeConfigService
{
    /**
     * 类型配置全量列表（按 sort_no 升序）
     */
    List<MoldTypeConfig> selectTypeList();

    /**
     * 启用中的类型下拉选项（allowedLifeMethods 已拆为数组）
     */
    List<MoldTypeOptionVO> selectTypeOptions();

    /**
     * 修改类型配置：仅允许改默认寿命方式、阈值、启用状态、排序与备注；
     * type_code/type_name 由种子固定，不接受修改。
     */
    void updateTypeConfig(MoldTypeConfig config, String operator);
}
