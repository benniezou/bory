package com.bory.weaver.api;

import java.util.Map;
import java.util.Set;

/**
 * 泛微 E10 服务端 API 路径常量目录：只收录有 E10 官方文档支撑的接口。
 *
 * <p>配套：{@link WeaverApiSpec}（目录项）、{@link WeaverApiCatalog}（检索）、
 * {@code bory-dataproc/docs/weaver-api-paths.md}（清单文档）。
 * 共 <b>16 条</b>路径 / 3 个分类，来源为台账 {@code E10泛微接口清单.md} §1 索引：
 * 统一认证中心 OAuth2（A1–A3）3 条、OpenAPI 组织同步（H1）1 条、
 * ebuilder 数据集 V2（E1–E6）6 条、SDK 示例对应的表格/字段/权限接口（L1–L4、F1、P1）6 条。
 *
 * <p><b>本目录不含 E9 遗留接口</b>：用户确认「只有 E10 没有 E9」后，
 * 原 302 条路径中的 286 条 E9 遗留路径与 29 个零调用方 E9 Service 已一并删除。
 *
 * <p>前缀体系：SDK 约定 host 为 {@code {baseUrl}/papi/openapi}，调用方以 {@code host + path} 拼接；
 * {@code SSO}/{@code OPENAPI} 为绝对路径，{@code API_RELATIVE} 为相对 host 的路径
 * （6 条 SDK 接口，可用 {@link #e10Absolute(String)} 归一到台账 §1 的写法）。
 * 完整 URL 与凭证注入仍由各 Service 自行处理（Body 顶层 {@code access_token} + {@code ebbusinessid} header），
 * 本目录不接管 HTTP 发送；{@link HttpMethod} 仅作元数据固化。
 *
 * @author bory
 */
public final class WeaverApiPaths
{
    /** 统一认证中心（用户级 TGT）前缀 */
    public static final String PREFIX_SSO = "/papi/sso/";
    /** OpenAPI 调用凭证体系前缀 */
    public static final String PREFIX_OPENAPI = "/papi/openapi/";
    /** SDK 风格相对路径前缀（host 已含 /papi/openapi） */
    public static final String PREFIX_API_RELATIVE = "/api/";
    /** SDK / Java 调用示例传入的 host 前缀（台账 §0 反查：{@code host = {baseUrl}/papi/openapi}）。 */
    public static final String E10_HOST_PREFIX = "/papi/openapi";

    /** 路径所属前缀体系（目录内仅这三类，无 E9 遗留前缀）。 */
    public enum PrefixKind { SSO, OPENAPI, API_RELATIVE }

    /** 目录固化的 HTTP method（来源：各 Service 的 {@code HttpUtils.sendPostJson/sendPost/sendGet} 真实调用）。 */
    public enum HttpMethod { GET, POST }

    /** 有 E10 官方文档支撑、但以相对路径形态存在的 6 条（L1–L4、F1、P1，台账 §1）。 */
    private static final Set<String> E10_DOCUMENTED_RELATIVE = Set.of(
            "/api/ebuilder/form/dataset/v1/getDetail",
            "/api/ebuilder/form/dataset/v1/getFields",
            "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters",
            "/api/ebuilder/form/formcfg/list/permission/v1/getList",
            "/api/ebuilder/form/formcfg/list/v1/getListDatas",
            "/api/ebuilder/form/formcfg/list/v1/listInit"
    );

    /** 16 条路径的 HTTP method：POST 15 / GET 1（A1 浏览器授权跳转），与台账 §1 文档「请求方式」一致。 */
    private static final Map<String, HttpMethod> METHODS = Map.ofEntries(
            Map.entry("/api/ebuilder/form/dataset/v1/getDetail", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/dataset/v1/getFields", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/permission/v1/getList", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/v1/getListDatas", HttpMethod.POST),
            Map.entry("/api/ebuilder/form/formcfg/list/v1/listInit", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/deleteData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/getAllData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/getDataById", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData", HttpMethod.POST),
            Map.entry("/papi/openapi/api/hrm/restful/syncDepartment", HttpMethod.POST),
            Map.entry("/papi/sso/oauth2.0/accessToken", HttpMethod.POST),
            Map.entry("/papi/sso/oauth2.0/authorize", HttpMethod.GET),
            Map.entry("/papi/sso/oauth2.0/profile", HttpMethod.POST)
    );

    /** 16 条路径均为纯路径，无查询串需要剥离。 */
    private static final Map<String, String> QUERY_HINTS = Map.of();

    private WeaverApiPaths() {}

    /** 判定路径所属前缀体系；不在三类前缀内的路径直接拒绝（不推断）。 */
    public static PrefixKind prefixKindOf(String path)
    {
        if (path == null) { throw new IllegalArgumentException("path 不能为空"); }
        if (path.startsWith(PREFIX_SSO)) { return PrefixKind.SSO; }
        if (path.startsWith(PREFIX_OPENAPI)) { return PrefixKind.OPENAPI; }
        if (path.startsWith(PREFIX_API_RELATIVE)) { return PrefixKind.API_RELATIVE; }
        throw new IllegalArgumentException("路径不属于 E10 前缀体系: " + path);
    }

    /** 返回被剥离的查询参数提示；本目录 16 条均无查询串，恒返回空串。 */
    public static String queryHint(String path)
    {
        return QUERY_HINTS.getOrDefault(path, "");
    }

    /**
     * 目录层「E10 风格归一视图」：把相对 host 的路径补上 {@link #E10_HOST_PREFIX}，
     * 得到与台账 §1 写法一致的绝对路径形态；{@code /papi/} 开头的绝对路径原样返回。
     * 依据台账 §0 由 Java SDK 示例反查的调用约定（{@code host = {baseUrl}/papi/openapi}，
     * 调用方以 {@code host + path} 拼接），等价于现有拼 URL 结果，仅用于展示/检索。
     */
    public static String e10Absolute(String path)
    {
        if (path == null || !path.startsWith("/"))
        {
            throw new IllegalArgumentException("非法的路径: " + path);
        }
        if (path.startsWith("/papi/"))
        {
            return path;
        }
        return E10_HOST_PREFIX + path;
    }

    /** 目录内 16 条路径均有 E10 官方文档支撑；未知路径返回 false。 */
    public static boolean isE10Documented(String path)
    {
        try
        {
            PrefixKind kind = prefixKindOf(path);
            return (kind == PrefixKind.SSO || kind == PrefixKind.OPENAPI)
                    || E10_DOCUMENTED_RELATIVE.contains(path);
        }
        catch (IllegalArgumentException e)
        {
            return false;
        }
    }

    /** 返回该路径固化的 HTTP method；未收录路径抛异常（不凭经验推断）。 */
    public static HttpMethod methodOf(String path)
    {
        if (path == null) { throw new IllegalArgumentException("路径不能为空"); }
        HttpMethod method = METHODS.get(path);
        if (method == null)
        {
            throw new IllegalArgumentException("路径未固化 HTTP method: " + path);
        }
        return method;
    }

    /** SsoOAuth2 类接口（3 条）。 */
    public static final class SsoOAuth2
    {
        private SsoOAuth2() {}

        public static final String ACCESS_TOKEN = "/papi/sso/oauth2.0/accessToken";
        public static final String AUTHORIZE = "/papi/sso/oauth2.0/authorize";
        public static final String PROFILE = "/papi/sso/oauth2.0/profile";
    }

    /** Hrm 类接口（1 条）。 */
    public static final class Hrm
    {
        private Hrm() {}

        public static final String SYNC_DEPARTMENT = "/papi/openapi/api/hrm/restful/syncDepartment";
    }

    /** Ebuilder 类接口（12 条）。 */
    public static final class Ebuilder
    {
        private Ebuilder() {}

        public static final String DELETE_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/deleteData";
        public static final String GET_ALL_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/getAllData";
        public static final String GET_ALL_DATA_COUNT = "/papi/openapi/api/ebuilder/form/dataset/v2/getAllDataCount";
        public static final String GET_DATA_BY_ID = "/papi/openapi/api/ebuilder/form/dataset/v2/getDataById";
        public static final String GET_DETAIL = "/api/ebuilder/form/dataset/v1/getDetail";
        public static final String GET_FIELDS = "/api/ebuilder/form/dataset/v1/getFields";
        public static final String GET_LIST = "/api/ebuilder/form/formcfg/list/permission/v1/getList";
        public static final String GET_LIST_DATAS = "/api/ebuilder/form/formcfg/list/v1/getListDatas";
        public static final String GET_SEARCH_FILTERS = "/api/ebuilder/form/formcfg/list/listFilter/v1/getSearchFilters";
        public static final String LIST_INIT = "/api/ebuilder/form/formcfg/list/v1/listInit";
        public static final String UPDATE_FORM_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/updateFormData";
        public static final String V2_SAVE_FORM_DATA = "/papi/openapi/api/ebuilder/form/dataset/v2/saveFormData";
    }

}
