package com.bory.dataproc.service;

import com.bory.dataproc.domain.AuthDefinition;

import java.util.List;

/**
 * 接口数据查询 服务层接口
 *
 * @author bory
 */
public interface IAuthService {

    /**
     * 根据接口定义获取接口数据
     *
     * @param definition 接口定义对象
     * @return 接口数据
     */
    List<?> getApiData(AuthDefinition definition);
}
