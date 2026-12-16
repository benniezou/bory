package com.bory.gad.purchase.service;

import java.util.List;
import java.util.Map;

/**
 * 行政采购字典读取。
 *
 * <p>字典权威来源是 {@code gad_dict_type / gad_dict_item}（F1/F2 要求行政物品不复用 ERP 字典），
 * 所以前端不能走 {@code /system/dict/data/type/**}，必须由本接口出数。
 */
public interface SupplyDictService {

    /** 本域已开放的字典编码，未列入的一律拒绝，避免变成任意字典读取口。 */
    List<String> supportedCodes();

    List<Map<String, Object>> items(String dictCode, Long companyId);
}
