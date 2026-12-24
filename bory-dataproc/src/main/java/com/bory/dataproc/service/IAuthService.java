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

    /**
     * 保存 E10 统一认证中心 OAuth2 授权回调返回的一次性授权码
     *
     * @param corpId 公司主键ID（auth_corp.id）
     * @param code 授权回调地址中的 code 参数
     */
    void saveAuthCode(Long corpId, String code);
}
