package com.bory.gad.resource.archive.vo;

import java.util.List;

/** 办公资源档案详情视图：主档 + 动态属性值 + 来源记录 + 归属关系。 */
public class ResourceArchiveDetailVO extends ResourceArchiveVO {

    private List<ResourceAttributeValueVO> attributeValues;

    private List<ResourceSourceVO> sources;

    private List<ResourceOwnershipVO> ownerships;

    public List<ResourceAttributeValueVO> getAttributeValues() { return attributeValues; }
    public void setAttributeValues(List<ResourceAttributeValueVO> attributeValues) { this.attributeValues = attributeValues; }
    public List<ResourceSourceVO> getSources() { return sources; }
    public void setSources(List<ResourceSourceVO> sources) { this.sources = sources; }
    public List<ResourceOwnershipVO> getOwnerships() { return ownerships; }
    public void setOwnerships(List<ResourceOwnershipVO> ownerships) { this.ownerships = ownerships; }
}
