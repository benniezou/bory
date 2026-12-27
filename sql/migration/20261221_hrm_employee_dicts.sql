-- 20261221_hrm_employee_dicts.sql
-- HRM 员工扩展信息字典种子：民族 / 婚姻状态 / 户口性质 / 学历。
-- 供员工新增/编辑抽屉下拉与员工详情展示复用；字典值长度均不超过 hr_employee_extension 对应列宽。
-- 幂等：sys_dict_type 按 dict_type 判存在；sys_dict_data 按 (dict_type, dict_value) 判存在。
-- 回滚（确认无业务数据引用时手工执行）：
--   DELETE FROM sys_dict_data WHERE dict_type IN ('hrm_ethnicity','hrm_marital_status','hrm_household_type','hrm_education_level');
--   DELETE FROM sys_dict_type WHERE dict_type IN ('hrm_ethnicity','hrm_marital_status','hrm_household_type','hrm_education_level');
SET NAMES utf8mb4;

-- ---------------------------------------------------------------------------
-- 字典类型
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '民族', 'hrm_ethnicity', '0', 'admin', sysdate(), 'HRM 员工民族字典'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'hrm_ethnicity');

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '婚姻状态', 'hrm_marital_status', '0', 'admin', sysdate(), 'HRM 员工婚姻状态字典'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'hrm_marital_status');

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '户口性质', 'hrm_household_type', '0', 'admin', sysdate(), 'HRM 员工户口性质字典'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'hrm_household_type');

INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
SELECT '学历', 'hrm_education_level', '0', 'admin', sysdate(), 'HRM 员工学历字典'
WHERE NOT EXISTS (SELECT 1 FROM sys_dict_type WHERE dict_type = 'hrm_education_level');

-- ---------------------------------------------------------------------------
-- 婚姻状态 hrm_marital_status
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, 'hrm_marital_status', 'default', 'N', '0', 'admin', sysdate(), 'HRM 员工婚姻状态'
FROM (
    SELECT 1 AS sort, '未婚' AS label, 'UNMARRIED' AS val
    UNION ALL SELECT 2, '已婚', 'MARRIED'
    UNION ALL SELECT 3, '离异', 'DIVORCED'
    UNION ALL SELECT 4, '丧偶', 'WIDOWED'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'hrm_marital_status' AND d.dict_value = t.val
);

-- ---------------------------------------------------------------------------
-- 户口性质 hrm_household_type
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, 'hrm_household_type', 'default', 'N', '0', 'admin', sysdate(), 'HRM 员工户口性质'
FROM (
    SELECT 1 AS sort, '农业户口' AS label, 'AGRICULTURAL' AS val
    UNION ALL SELECT 2, '非农业户口', 'NON_AGRICULTURAL'
    UNION ALL SELECT 3, '居民户口', 'RESIDENT'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'hrm_household_type' AND d.dict_value = t.val
);

-- ---------------------------------------------------------------------------
-- 学历 hrm_education_level
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, 'hrm_education_level', 'default', 'N', '0', 'admin', sysdate(), 'HRM 员工学历'
FROM (
    SELECT 1 AS sort, '初中及以下' AS label, 'PRIMARY_OR_BELOW' AS val
    UNION ALL SELECT 2, '高中', 'HIGH_SCHOOL'
    UNION ALL SELECT 3, '中专/中技', 'SECONDARY_VOCATIONAL'
    UNION ALL SELECT 4, '大专', 'ASSOCIATE'
    UNION ALL SELECT 5, '本科', 'BACHELOR'
    UNION ALL SELECT 6, '硕士', 'MASTER'
    UNION ALL SELECT 7, '博士', 'DOCTOR'
    UNION ALL SELECT 8, '其他', 'OTHER'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'hrm_education_level' AND d.dict_value = t.val
);

-- ---------------------------------------------------------------------------
-- 民族 hrm_ethnicity（56 个民族）
-- ---------------------------------------------------------------------------
INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, list_class, is_default, status, create_by, create_time, remark)
SELECT t.sort, t.label, t.val, 'hrm_ethnicity', 'default', 'N', '0', 'admin', sysdate(), 'HRM 员工民族'
FROM (
    SELECT 1 AS sort, '汉族' AS label, 'HAN' AS val
    UNION ALL SELECT 2, '蒙古族', 'MONGOL'
    UNION ALL SELECT 3, '回族', 'HUI'
    UNION ALL SELECT 4, '藏族', 'TIBETAN'
    UNION ALL SELECT 5, '维吾尔族', 'UYGHUR'
    UNION ALL SELECT 6, '苗族', 'MIAO'
    UNION ALL SELECT 7, '彝族', 'YI'
    UNION ALL SELECT 8, '壮族', 'ZHUANG'
    UNION ALL SELECT 9, '布依族', 'BOUYEI'
    UNION ALL SELECT 10, '朝鲜族', 'KOREAN'
    UNION ALL SELECT 11, '满族', 'MAN'
    UNION ALL SELECT 12, '侗族', 'DONG'
    UNION ALL SELECT 13, '瑶族', 'YAO'
    UNION ALL SELECT 14, '白族', 'BAI'
    UNION ALL SELECT 15, '土家族', 'TUJIA'
    UNION ALL SELECT 16, '哈尼族', 'HANI'
    UNION ALL SELECT 17, '哈萨克族', 'KAZAKH'
    UNION ALL SELECT 18, '傣族', 'DAI'
    UNION ALL SELECT 19, '黎族', 'LI'
    UNION ALL SELECT 20, '傈僳族', 'LISU'
    UNION ALL SELECT 21, '佤族', 'VA'
    UNION ALL SELECT 22, '畲族', 'SHE'
    UNION ALL SELECT 23, '高山族', 'GAOSHAN'
    UNION ALL SELECT 24, '拉祜族', 'LAHU'
    UNION ALL SELECT 25, '水族', 'SUI'
    UNION ALL SELECT 26, '东乡族', 'DONGXIANG'
    UNION ALL SELECT 27, '纳西族', 'NAXI'
    UNION ALL SELECT 28, '景颇族', 'JINGPO'
    UNION ALL SELECT 29, '柯尔克孜族', 'KYRGYZ'
    UNION ALL SELECT 30, '土族', 'TU'
    UNION ALL SELECT 31, '达斡尔族', 'DAGUR'
    UNION ALL SELECT 32, '仫佬族', 'MULAM'
    UNION ALL SELECT 33, '羌族', 'QIANG'
    UNION ALL SELECT 34, '布朗族', 'BLANG'
    UNION ALL SELECT 35, '撒拉族', 'SALAR'
    UNION ALL SELECT 36, '毛南族', 'MAONAN'
    UNION ALL SELECT 37, '仡佬族', 'GELAO'
    UNION ALL SELECT 38, '锡伯族', 'XIBE'
    UNION ALL SELECT 39, '阿昌族', 'ACHANG'
    UNION ALL SELECT 40, '普米族', 'PUMI'
    UNION ALL SELECT 41, '塔吉克族', 'TAJIK'
    UNION ALL SELECT 42, '怒族', 'NU'
    UNION ALL SELECT 43, '乌孜别克族', 'UZBEK'
    UNION ALL SELECT 44, '俄罗斯族', 'RUSSIAN'
    UNION ALL SELECT 45, '鄂温克族', 'EVENKI'
    UNION ALL SELECT 46, '德昂族', 'DEANG'
    UNION ALL SELECT 47, '保安族', 'BONAN'
    UNION ALL SELECT 48, '裕固族', 'YUGUR'
    UNION ALL SELECT 49, '京族', 'GIN'
    UNION ALL SELECT 50, '塔塔尔族', 'TATAR'
    UNION ALL SELECT 51, '独龙族', 'DERUNG'
    UNION ALL SELECT 52, '鄂伦春族', 'OROQEN'
    UNION ALL SELECT 53, '赫哲族', 'NANAI'
    UNION ALL SELECT 54, '门巴族', 'MONBA'
    UNION ALL SELECT 55, '珞巴族', 'LHOPA'
    UNION ALL SELECT 56, '基诺族', 'JINO'
) t
WHERE NOT EXISTS (
    SELECT 1 FROM sys_dict_data d WHERE d.dict_type = 'hrm_ethnicity' AND d.dict_value = t.val
);

-- ---------------------------------------------------------------------------
-- 执行后核对
-- ---------------------------------------------------------------------------
SELECT dict_type, COUNT(*) AS dict_count
FROM sys_dict_data
WHERE dict_type IN ('hrm_ethnicity', 'hrm_marital_status', 'hrm_household_type', 'hrm_education_level')
GROUP BY dict_type
ORDER BY dict_type;
