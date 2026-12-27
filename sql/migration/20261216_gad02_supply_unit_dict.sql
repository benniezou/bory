-- GAD-02 行政物品计量单位字典（02.1.1 §5.2 步骤 6 / IT-E04）
-- 依据 F1/F2：行政单位走 GAD 自有字典 gad_dict_*，不引用 ERP 物料单位主数据。

SET @type_id := 2026121616100000001;

INSERT INTO gad_dict_type (id, company_id, dict_code, dict_name, dict_scope, status, description,
                           created_by, created_at, updated_by, updated_at, version_no)
SELECT @type_id, 0, 'gad_supply_unit', '行政物品计量单位', 'GLOBAL', 'ACTIVE',
       '行政物品建档与库存/采购单位编码来源', 1, NOW(3), 1, NOW(3), 0
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM gad_dict_type t WHERE t.dict_code = 'gad_supply_unit');

INSERT INTO gad_dict_item (id, dict_type_id, item_code, item_name, parent_item_id, sort_order,
                           is_default, status, extra_value, description,
                           created_by, created_at, updated_by, updated_at)
SELECT x.item_id, @type_id, x.item_code, x.item_name, NULL, x.sort_order,
       '0', 'ACTIVE', x.extra_value, NULL, 1, NOW(3), 1, NOW(3)
FROM (
    SELECT 2026121616100001001 AS item_id, 'PC'    AS item_code, '个'  AS item_name, 1  AS sort_order, 'count' AS extra_value
    UNION ALL SELECT 2026121616100001002, 'PACK',   '包',  2,  'count'
    UNION ALL SELECT 2026121616100001003, 'BOX',    '箱',  3,  'count'
    UNION ALL SELECT 2026121616100001004, 'CARTON', '纸箱', 4, 'count'
    UNION ALL SELECT 2026121616100001005, 'BAG',    '袋',  5,  'count'
    UNION ALL SELECT 2026121616100001006, 'BOTTLE', '瓶',  6,  'volume'
    UNION ALL SELECT 2026121616100001007, 'CAN',    '罐',  7,  'volume'
    UNION ALL SELECT 2026121616100001008, 'BARREL', '桶',  8,  'volume'
    UNION ALL SELECT 2026121616100001009, 'ROLL',   '卷',  9,  'length'
    UNION ALL SELECT 2026121616100001010, 'SET',    '套',  10, 'count'
    UNION ALL SELECT 2026121616100001011, 'PIECE',  '件',  11, 'count'
    UNION ALL SELECT 2026121616100001012, 'SHEET',  '张',  12, 'count'
    UNION ALL SELECT 2026121616100001013, 'DEVICE', '台',  13, 'count'
    UNION ALL SELECT 2026121616100001014, 'M',      '米',  14, 'length'
    UNION ALL SELECT 2026121616100001015, 'KG',     '千克', 15, 'weight'
    UNION ALL SELECT 2026121616100001016, 'G',      '克',  16, 'weight'
    UNION ALL SELECT 2026121616100001017, 'L',      '升',  17, 'volume'
    UNION ALL SELECT 2026121616100001018, 'ML',     '毫升', 18, 'volume'
) x
WHERE NOT EXISTS (SELECT 1 FROM gad_dict_item i
                  WHERE i.dict_type_id = @type_id AND i.item_code = x.item_code);
