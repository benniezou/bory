package com.bory.gad.purchase.service.impl;

import com.bory.common.exception.ServiceException;
import com.bory.gad.common.support.OperatorContext;
import com.bory.gad.purchase.constants.ItemRules;
import com.bory.gad.purchase.mapper.SupplyDictMapper;
import com.bory.gad.purchase.service.SupplyDictService;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 行政字典读取。
 *
 * <p>只放白名单编码：本接口不给权限码（填单时人人要用），
 * 一旦接受任意 dictCode 就等于把 GAD 全部字典暴露成公共读取口。
 */
@Service
public class SupplyDictServiceImpl implements SupplyDictService {

    private static final List<String> SUPPORTED = Collections.unmodifiableList(Arrays.asList(
            ItemRules.UNIT_DICT_CODE, "gad_provider_attachment_category"));

    private final SupplyDictMapper dictMapper;


    public SupplyDictServiceImpl(SupplyDictMapper dictMapper) {
        this.dictMapper = dictMapper;
    }

    @Override
    public List<String> supportedCodes() {
        return SUPPORTED;
    }

    @Override
    public List<Map<String, Object>> items(String dictCode) {
        String code = dictCode == null ? null : dictCode.trim();
        if (code == null || !SUPPORTED.contains(code)) {
            throw new ServiceException("该字典未开放查询");
        }
        return dictMapper.selectActiveItemsAllCompanies(code);
    }
}
