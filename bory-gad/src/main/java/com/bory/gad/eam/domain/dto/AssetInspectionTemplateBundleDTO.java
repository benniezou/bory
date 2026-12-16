package com.bory.gad.eam.domain.dto;

import com.bory.gad.eam.domain.AssetInspectionTemplate;
import com.bory.gad.eam.domain.AssetInspectionTemplateItem;
import java.io.Serializable;
import java.util.List;

public class AssetInspectionTemplateBundleDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private AssetInspectionTemplate template;
    private List<AssetInspectionTemplateItem> items;

    public AssetInspectionTemplate getTemplate() { return template; }
    public void setTemplate(AssetInspectionTemplate template) { this.template = template; }
    public List<AssetInspectionTemplateItem> getItems() { return items; }
    public void setItems(List<AssetInspectionTemplateItem> items) { this.items = items; }
}
