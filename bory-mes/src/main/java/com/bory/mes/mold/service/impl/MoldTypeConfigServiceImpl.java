package com.bory.mes.mold.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.bory.common.exception.ServiceException;
import com.bory.mes.mold.domain.MoldTypeConfig;
import com.bory.mes.mold.domain.vo.MoldTypeOptionVO;
import com.bory.mes.mold.mapper.MoldTypeConfigMapper;
import com.bory.mes.mold.service.IMoldTypeConfigService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 模具类型配置服务实现
 * <p>
 * 类型编码与名称由种子固定（INJECTION/STAMPING/DIE_CASTING/OTHER_MOLD/FIXTURE），
 * 页面只允许改默认寿命方式、三级阈值、启用状态、排序与备注。
 * allowed_life_methods 在库中是逗号串，只在 type-options 输出时拆成数组，
 * 存储格式不外泄给前端。
 * </p>
 *
 * @author bory
 * @date 2026-12-05
 */
@Service
public class MoldTypeConfigServiceImpl implements IMoldTypeConfigService
{
    /** 允许的寿命方式白名单（C11：不用 JSON 列，逗号串 + 白名单校验） */
    private static final String LIFE_METHOD_COUNTER = "COUNTER";

    /** 允许的寿命方式：产量 */
    private static final String LIFE_METHOD_OUTPUT_QTY = "OUTPUT_QTY";

    @Autowired
    private MoldTypeConfigMapper moldTypeConfigMapper;

    @Override
    public List<MoldTypeConfig> selectTypeList()
    {
        return moldTypeConfigMapper.selectList(new LambdaQueryWrapper<MoldTypeConfig>()
                .orderByAsc(MoldTypeConfig::getSortNo)
                .orderByAsc(MoldTypeConfig::getTypeCode));
    }

    @Override
    public List<MoldTypeOptionVO> selectTypeOptions()
    {
        List<MoldTypeConfig> configs = moldTypeConfigMapper.selectList(new LambdaQueryWrapper<MoldTypeConfig>()
                .eq(MoldTypeConfig::getEnabled, 1)
                .orderByAsc(MoldTypeConfig::getSortNo)
                .orderByAsc(MoldTypeConfig::getTypeCode));
        List<MoldTypeOptionVO> options = new ArrayList<>(configs.size());
        for (MoldTypeConfig config : configs)
        {
            MoldTypeOptionVO vo = new MoldTypeOptionVO();
            vo.setTypeCode(config.getTypeCode());
            vo.setTypeName(config.getTypeName());
            vo.setDefaultLifeMethod(config.getLifeMethod());
            vo.setAllowedLifeMethods(splitLifeMethods(config.getAllowedLifeMethods()));
            vo.setLifeUnit(config.getLifeUnit());
            vo.setWarningRate(config.getWarningRate());
            vo.setAlarmRate(config.getAlarmRate());
            vo.setCriticalRate(config.getCriticalRate());
            vo.setSortNo(config.getSortNo());
            options.add(vo);
        }
        return options;
    }

    @Override
    @Transactional
    public void updateTypeConfig(MoldTypeConfig config, String operator)
    {
        if (config == null || config.getId() == null)
        {
            throw new ServiceException("模具类型配置ID不能为空");
        }
        MoldTypeConfig existing = moldTypeConfigMapper.selectById(config.getId());
        if (existing == null)
        {
            throw new ServiceException("模具类型配置不存在：" + config.getId());
        }

        List<String> allowed = splitLifeMethods(existing.getAllowedLifeMethods());
        String lifeMethod = config.getLifeMethod();
        if (StringUtils.hasText(lifeMethod))
        {
            String normalized = lifeMethod.trim();
            if (!isKnownLifeMethod(normalized) || !allowed.contains(normalized))
            {
                throw new ServiceException("默认寿命方式必须在允许范围内：" + allowed);
            }
        }
        else
        {
            lifeMethod = existing.getLifeMethod();
        }

        BigDecimal warningRate = config.getWarningRate() != null ? config.getWarningRate() : existing.getWarningRate();
        BigDecimal alarmRate = config.getAlarmRate() != null ? config.getAlarmRate() : existing.getAlarmRate();
        BigDecimal criticalRate = config.getCriticalRate() != null ? config.getCriticalRate() : existing.getCriticalRate();
        validateRates(warningRate, alarmRate, criticalRate);

        if (config.getEnabled() != null && config.getEnabled() != 0 && config.getEnabled() != 1)
        {
            throw new ServiceException("启用状态只能为 0 或 1");
        }
        if (config.getSortNo() != null && config.getSortNo() < 0)
        {
            throw new ServiceException("排序号不能为负数");
        }

        MoldTypeConfig update = new MoldTypeConfig();
        update.setId(existing.getId());
        update.setLifeMethod(lifeMethod.trim());
        update.setWarningRate(warningRate);
        update.setAlarmRate(alarmRate);
        update.setCriticalRate(criticalRate);
        update.setEnabled(config.getEnabled());
        update.setSortNo(config.getSortNo());
        // 备注允许清空：空串视为显式清空，null 视为不修改
        if (config.getRemark() != null)
        {
            update.setRemark(config.getRemark().trim());
        }
        if (StringUtils.hasText(operator))
        {
            update.setUpdateBy(operator.trim());
        }
        moldTypeConfigMapper.updateById(update);
    }

    /**
     * 逗号串拆数组：忽略空项与重复项，保持库中原顺序。
     */
    private List<String> splitLifeMethods(String raw)
    {
        List<String> methods = new ArrayList<>();
        if (!StringUtils.hasText(raw))
        {
            return methods;
        }
        for (String part : raw.split(","))
        {
            String method = part.trim();
            if (!method.isEmpty() && !methods.contains(method))
            {
                methods.add(method);
            }
        }
        return methods;
    }

    private boolean isKnownLifeMethod(String method)
    {
        return LIFE_METHOD_COUNTER.equals(method) || LIFE_METHOD_OUTPUT_QTY.equals(method);
    }

    /**
     * 三级阈值必须严格递增且落在 (0, 100]：70/85/95 是默认值，
     * 90/90/100 这类配置会让预警等级永远无法区分，因此在入口拒绝。
     */
    private void validateRates(BigDecimal warningRate, BigDecimal alarmRate, BigDecimal criticalRate)
    {
        if (warningRate == null || alarmRate == null || criticalRate == null)
        {
            throw new ServiceException("三级预警阈值不能为空");
        }
        if (warningRate.compareTo(BigDecimal.ZERO) <= 0 || criticalRate.compareTo(BigDecimal.valueOf(100)) > 0)
        {
            throw new ServiceException("预警阈值必须大于 0 且不超过 100");
        }
        if (warningRate.compareTo(alarmRate) >= 0 || alarmRate.compareTo(criticalRate) >= 0)
        {
            throw new ServiceException("预警阈值必须满足：提醒 < 预警 < 高风险");
        }
    }
}
