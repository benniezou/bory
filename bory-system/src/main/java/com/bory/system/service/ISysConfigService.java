package com.bory.system.service;

import java.util.List;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.bory.system.domain.SysConfig;

/**
 * 参数配置 服务层
 * 
 * @author bory
 */
public interface ISysConfigService
{
    /**
     * 查询参数配置信息
     * 
     * @param configId 参数配置ID
     * @return 参数配置信息
     */
    public SysConfig selectConfigById(Long configId);

    /**
     * 根据键名查询参数配置信息
     * 
     * @param configKey 参数键名
     * @return 参数键值
     */
    public String selectConfigByKey(String configKey);

    /**
     * 获取验证码开关
     * 
     * @return true开启，false关闭
     */
    public boolean selectCaptchaEnabled();

    /**
     * 获取密码复杂度开关（BORY-12-0070，参数键 sys.account.passwordComplexity）
     * <p>
     * 未配置时默认开启，与基线行为一致；关闭后设置密码仅校验非空与长度。
     * </p>
     * 
     * @return true开启，false关闭
     */
    public boolean selectPasswordComplexityEnabled();

    /**
     * 查询参数配置列表
     * 
     * @param config 参数配置信息
     * @return 参数配置集合
     */
    public List<SysConfig> selectConfigList(SysConfig config);

    /**
     * 分页查询参数配置列表（page 透传到 Mapper，拦截器在此改写 SQL）
     */
    public IPage<SysConfig> selectConfigPage(IPage<SysConfig> page, SysConfig config);

    /**
     * 新增参数配置
     * 
     * @param config 参数配置信息
     * @return 结果
     */
    public int insertConfig(SysConfig config);

    /**
     * 修改参数配置
     * 
     * @param config 参数配置信息
     * @return 结果
     */
    public int updateConfig(SysConfig config);

    /**
     * 批量删除参数信息
     * 
     * @param configIds 需要删除的参数ID
     */
    public void deleteConfigByIds(Long[] configIds);

    /**
     * 加载参数缓存数据
     */
    public void loadingConfigCache();

    /**
     * 清空参数缓存数据
     */
    public void clearConfigCache();

    /**
     * 重置参数缓存数据
     */
    public void resetConfigCache();

    /**
     * 校验参数键名是否唯一
     * 
     * @param config 参数信息
     * @return 结果
     */
    public boolean checkConfigKeyUnique(SysConfig config);
}
