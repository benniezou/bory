package com.bory.system.service.impl;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.bory.common.constant.UserConstants;
import com.bory.common.core.domain.entity.SysDictData;
import com.bory.common.exception.ServiceException;
import com.bory.common.utils.DictUtils;
import com.bory.common.utils.StringUtils;
import com.bory.common.utils.TransactionUtils;
import com.bory.system.mapper.SysDictDataMapper;
import com.bory.system.service.ISysDictDataService;

/**
 * 字典 业务层处理
 * 
 * @author bory
 */
@Service
public class SysDictDataServiceImpl extends ServiceImpl<SysDictDataMapper, SysDictData> implements ISysDictDataService
{
    @Autowired
    private SysDictDataMapper dictDataMapper;

    /**
     * 根据条件分页查询字典数据
     * 
     * @param dictData 字典数据信息
     * @return 字典数据集合信息
     */
    @Override
    public List<SysDictData> selectDictDataList(SysDictData dictData)
    {
        return dictDataMapper.selectDictDataList(dictData);
    }

    /**
     * 分页查询：records 回填到 page 上，total 由拦截器的 count 查询算出
     */
    @Override
    public IPage<SysDictData> selectDictDataPage(IPage<SysDictData> page, SysDictData dictData)
    {
        page.setRecords(dictDataMapper.selectDictDataPage(page, dictData));
        return page;
    }

    /**
     * 根据字典类型和字典键值查询字典数据信息
     * 
     * @param dictType 字典类型
     * @param dictValue 字典键值
     * @return 字典标签
     */
    @Override
    public String selectDictLabel(String dictType, String dictValue)
    {
        return dictDataMapper.selectDictLabel(dictType, dictValue);
    }

    /**
     * 根据字典数据ID查询信息
     * 
     * @param dictCode 字典数据ID
     * @return 字典数据
     */
    @Override
    public SysDictData selectDictDataById(Long dictCode)
    {
        return dictDataMapper.selectDictDataById(dictCode);
    }

    /**
     * 校验字典数据在同类型内是否唯一（字典值类型内唯一）
     * 
     * @param dictData 字典数据信息
     * @return 结果
     */
    @Override
    public boolean checkDictDataUnique(SysDictData dictData)
    {
        Long dictCode = StringUtils.isNull(dictData.getDictCode()) ? -1L : dictData.getDictCode();
        SysDictData data = dictDataMapper.checkDictDataUnique(dictData);
        if (StringUtils.isNotNull(data) && data.getDictCode().longValue() != dictCode.longValue())
        {
            return UserConstants.NOT_UNIQUE;
        }
        return UserConstants.UNIQUE;
    }

    /**
     * 批量删除字典数据信息
     * 
     * @param dictCodes 需要删除的字典数据ID
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteDictDataByIds(Long[] dictCodes)
    {
        if (dictCodes == null || dictCodes.length == 0)
        {
            return;
        }
        Set<String> dictTypes = new LinkedHashSet<>();
        for (Long dictCode : dictCodes)
        {
            SysDictData data = selectDictDataById(dictCode);
            if (data == null)
            {
                throw new ServiceException(String.format("字典数据不存在：%1$s", dictCode));
            }
            dictTypes.add(data.getDictType());
        }
        dictDataMapper.deleteDictDataByIds(dictCodes);
        Map<String, List<SysDictData>> cacheUpdates = new LinkedHashMap<>();
        for (String dictType : dictTypes)
        {
            cacheUpdates.put(dictType, dictDataMapper.selectDictDataByType(dictType));
        }
        TransactionUtils.afterCommit(() -> cacheUpdates.forEach(DictUtils::setDictCache));
    }

    /**
     * 新增保存字典数据信息
     * 
     * @param data 字典数据信息
     * @return 结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertDictData(SysDictData data)
    {
        int row = dictDataMapper.insertDictData(data);
        if (row > 0)
        {
            List<SysDictData> dictDatas = dictDataMapper.selectDictDataByType(data.getDictType());
            TransactionUtils.afterCommit(() -> DictUtils.setDictCache(data.getDictType(), dictDatas));
        }
        return row;
    }

    /**
     * 修改保存字典数据信息
     * 
     * @param data 字典数据信息
     * @return 结果
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDictData(SysDictData data)
    {
        SysDictData oldData = data.getDictCode() == null ? null : dictDataMapper.selectDictDataById(data.getDictCode());
        int row = dictDataMapper.updateDictData(data);
        if (row > 0)
        {
            Set<String> dictTypes = new LinkedHashSet<>();
            if (oldData != null)
            {
                dictTypes.add(oldData.getDictType());
            }
            if (data.getDictType() != null)
            {
                dictTypes.add(data.getDictType());
            }
            Map<String, List<SysDictData>> cacheUpdates = new LinkedHashMap<>();
            for (String dictType : dictTypes)
            {
                cacheUpdates.put(dictType, dictDataMapper.selectDictDataByType(dictType));
            }
            TransactionUtils.afterCommit(() -> cacheUpdates.forEach(DictUtils::setDictCache));
        }
        return row;
    }
}
