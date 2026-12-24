
package com.bory.weaver.pojo.eb.res.table.vo;

import java.io.Serializable;
import java.util.List;

public class TableDataVo
implements Serializable {
    private String listId;
    private String commonSearchType;
    private List<CommonFilter> commonFilters;
    private List<String> quickFilters;
    private List<String> groupFilters;
    private ListBaseInfo listBaseInfo;
    private Integer pageSize;
    private boolean hasRight;
    private String statisticsPosition;
    private String groupField;
    private String conditionId;
    private boolean lackParam;
    private Integer hasOldPage;
    private String appId;
    private String name;
    private String objid;
    private String viewType;
    private String isShowFollow;
    private List<String> listGroups;
    private boolean hasLeftGroup;
    private String id;
    private String dataid;
    private String selectedType;
    private String relation;
    private String containExtra;
    private LevelScope levelScope;
    private String jobLevel;
    private String jobLevelTextSpan;
    private String pageUid;
    private String tableType;
    private boolean showCheck;
    private boolean ellipsis;
    private Integer total;
    private Integer current;
    private List<Column> columns;
    private List<String> operates;
    private List<String> data;
    private List<String> displayData;
    private List<String> operatesPermission;
    private List<String> checkBoxPermission;
    private String module;
    private boolean hasMore;
    private Integer pageSizeFromPageUid;

    public String getPageUid() {
        return this.pageUid;
    }

    public void setPageUid(String pageUid) {
        this.pageUid = pageUid;
    }

    public String getTableType() {
        return this.tableType;
    }

    public void setTableType(String tableType) {
        this.tableType = tableType;
    }

    public boolean isShowCheck() {
        return this.showCheck;
    }

    public void setShowCheck(boolean showCheck) {
        this.showCheck = showCheck;
    }

    public boolean isEllipsis() {
        return this.ellipsis;
    }

    public void setEllipsis(boolean ellipsis) {
        this.ellipsis = ellipsis;
    }

    public Integer getTotal() {
        return this.total;
    }

    public void setTotal(Integer total) {
        this.total = total;
    }

    public Integer getCurrent() {
        return this.current;
    }

    public void setCurrent(Integer current) {
        this.current = current;
    }

    public List<Column> getColumns() {
        return this.columns;
    }

    public void setColumns(List<Column> columns) {
        this.columns = columns;
    }

    public List<String> getOperates() {
        return this.operates;
    }

    public void setOperates(List<String> operates) {
        this.operates = operates;
    }

    public List<String> getData() {
        return this.data;
    }

    public void setData(List<String> data) {
        this.data = data;
    }

    public List<String> getDisplayData() {
        return this.displayData;
    }

    public void setDisplayData(List<String> displayData) {
        this.displayData = displayData;
    }

    public List<String> getOperatesPermission() {
        return this.operatesPermission;
    }

    public void setOperatesPermission(List<String> operatesPermission) {
        this.operatesPermission = operatesPermission;
    }

    public List<String> getCheckBoxPermission() {
        return this.checkBoxPermission;
    }

    public void setCheckBoxPermission(List<String> checkBoxPermission) {
        this.checkBoxPermission = checkBoxPermission;
    }

    public String getModule() {
        return this.module;
    }

    public void setModule(String module) {
        this.module = module;
    }

    public boolean isHasMore() {
        return this.hasMore;
    }

    public void setHasMore(boolean hasMore) {
        this.hasMore = hasMore;
    }

    public Integer getPageSizeFromPageUid() {
        return this.pageSizeFromPageUid;
    }

    public void setPageSizeFromPageUid(Integer pageSizeFromPageUid) {
        this.pageSizeFromPageUid = pageSizeFromPageUid;
    }

    public String getId() {
        return this.id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getDataid() {
        return this.dataid;
    }

    public void setDataid(String dataid) {
        this.dataid = dataid;
    }

    public String getSelectedType() {
        return this.selectedType;
    }

    public void setSelectedType(String selectedType) {
        this.selectedType = selectedType;
    }

    public String getRelation() {
        return this.relation;
    }

    public void setRelation(String relation) {
        this.relation = relation;
    }

    public String getContainExtra() {
        return this.containExtra;
    }

    public void setContainExtra(String containExtra) {
        this.containExtra = containExtra;
    }

    public LevelScope getLevelScope() {
        return this.levelScope;
    }

    public void setLevelScope(LevelScope levelScope) {
        this.levelScope = levelScope;
    }

    public String getJobLevel() {
        return this.jobLevel;
    }

    public void setJobLevel(String jobLevel) {
        this.jobLevel = jobLevel;
    }

    public String getJobLevelTextSpan() {
        return this.jobLevelTextSpan;
    }

    public void setJobLevelTextSpan(String jobLevelTextSpan) {
        this.jobLevelTextSpan = jobLevelTextSpan;
    }

    public ListBaseInfo getListBaseInfo() {
        return this.listBaseInfo;
    }

    public void setListBaseInfo(ListBaseInfo listBaseInfo) {
        this.listBaseInfo = listBaseInfo;
    }

    public Integer getPageSize() {
        return this.pageSize;
    }

    public void setPageSize(Integer pageSize) {
        this.pageSize = pageSize;
    }

    public boolean isHasRight() {
        return this.hasRight;
    }

    public void setHasRight(boolean hasRight) {
        this.hasRight = hasRight;
    }

    public String getStatisticsPosition() {
        return this.statisticsPosition;
    }

    public void setStatisticsPosition(String statisticsPosition) {
        this.statisticsPosition = statisticsPosition;
    }

    public String getGroupField() {
        return this.groupField;
    }

    public void setGroupField(String groupField) {
        this.groupField = groupField;
    }

    public String getConditionId() {
        return this.conditionId;
    }

    public void setConditionId(String conditionId) {
        this.conditionId = conditionId;
    }

    public boolean isLackParam() {
        return this.lackParam;
    }

    public void setLackParam(boolean lackParam) {
        this.lackParam = lackParam;
    }

    public Integer getHasOldPage() {
        return this.hasOldPage;
    }

    public void setHasOldPage(Integer hasOldPage) {
        this.hasOldPage = hasOldPage;
    }

    public String getAppId() {
        return this.appId;
    }

    public void setAppId(String appId) {
        this.appId = appId;
    }

    public String getName() {
        return this.name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getObjid() {
        return this.objid;
    }

    public void setObjid(String objid) {
        this.objid = objid;
    }

    public String getViewType() {
        return this.viewType;
    }

    public void setViewType(String viewType) {
        this.viewType = viewType;
    }

    public String getIsShowFollow() {
        return this.isShowFollow;
    }

    public void setIsShowFollow(String isShowFollow) {
        this.isShowFollow = isShowFollow;
    }

    public List<String> getListGroups() {
        return this.listGroups;
    }

    public void setListGroups(List<String> listGroups) {
        this.listGroups = listGroups;
    }

    public boolean isHasLeftGroup() {
        return this.hasLeftGroup;
    }

    public void setHasLeftGroup(boolean hasLeftGroup) {
        this.hasLeftGroup = hasLeftGroup;
    }

    public String getListId() {
        return this.listId;
    }

    public void setListId(String listId) {
        this.listId = listId;
    }

    public String getCommonSearchType() {
        return this.commonSearchType;
    }

    public void setCommonSearchType(String commonSearchType) {
        this.commonSearchType = commonSearchType;
    }

    public List<CommonFilter> getCommonFilters() {
        return this.commonFilters;
    }

    public void setCommonFilters(List<CommonFilter> commonFilters) {
        this.commonFilters = commonFilters;
    }

    public List<String> getQuickFilters() {
        return this.quickFilters;
    }

    public void setQuickFilters(List<String> quickFilters) {
        this.quickFilters = quickFilters;
    }

    public List<String> getGroupFilters() {
        return this.groupFilters;
    }

    public void setGroupFilters(List<String> groupFilters) {
        this.groupFilters = groupFilters;
    }
}

