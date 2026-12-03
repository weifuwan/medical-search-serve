package com.jiayuan.modules.searchv2.service.impl;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.search.request.SearchRequest;
import com.jiayuan.modules.search.service.LogSearchService;
import com.jiayuan.modules.search.service.ResultFieldService;
import com.jiayuan.modules.searchv2.component.SearchV2Component;
import com.jiayuan.modules.searchv2.modal.SearchVo;
import com.jiayuan.modules.searchv2.service.SearchServiceV2;
import com.jiayuan.modules.security.user.SecurityUser;
import com.jiayuan.modules.template.dto.FieldDTO;
import com.jiayuan.modules.template.dto.TemplateDTO;
import com.jiayuan.modules.template.dto.TemplateSearchConfig;
import com.jiayuan.modules.template.service.TableFieldService;
import com.jiayuan.modules.template.service.TemplateService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
public class SearchServiceV2Impl implements SearchServiceV2 {

    @Resource
    private ResultFieldService resultFieldService;

    @Resource
    private SearchV2Component searchV2Component;

    @Resource
    private LogSearchService logSearchService;

    @Resource
    private TemplateService templateService;

    @Resource
    private TableFieldService tableFieldService;

    @Override
    public SearchVo search(SearchRequest request) {
        return doSearch(request, true);
    }

    @Override
    public SearchVo searchForSnapshot(SearchRequest request) {
        return doSearch(request, false);
    }

    private SearchVo doSearch(SearchRequest request, boolean saveSearchLog) {
        List<FieldDTO> columns = resultFieldService.getUserShowFieldList();
        if (request.getTemplateId() != null) {
            TemplateDTO template = templateService.get(request.getTemplateId());
            if (template == null || Objects.equals(template.getIsDeleted(), 1)
                    || (!Objects.equals(template.getUseScope(), 0)
                    && !Objects.equals(template.getCreator(), SecurityUser.getUserId()))) {
                throw new BizException("无权使用该检索模板");
            }
            TemplateSearchConfig config = TemplateSearchConfig.parse(template.getSearchConfig());
            if (config != null) {
                request.setScopeExpression(config.getScopeExpression());
                if (config.getDimension() != null && request.getDimension() == null) {
                    request.setDimension(config.getDimension());
                }
                List<TemplateSearchConfig.Sort> configuredSorts = config.getEffectiveSorts();
                if (!configuredSorts.isEmpty()
                        || config.getColumns() != null && !config.getColumns().isEmpty()) {
                    Map<String, FieldDTO> available = new LinkedHashMap<>();
                    for (FieldDTO field : tableFieldService.getShowFieldsByTableId("ms_visit_record")) {
                        available.put(field.getFieldCode(), field);
                    }
                    if (!configuredSorts.isEmpty()) {
                        List<com.jiayuan.modules.search.request.SearchSortDTO> sorts = new ArrayList<>();
                        for (TemplateSearchConfig.Sort configuredSort : configuredSorts) {
                            if (!"ms_visit_record".equals(configuredSort.getTableCode())
                                    || !available.containsKey(configuredSort.getFieldCode())) {
                                throw new BizException("检索模板中的排序字段已不可用");
                            }
                            com.jiayuan.modules.search.request.SearchSortDTO sort =
                                    new com.jiayuan.modules.search.request.SearchSortDTO();
                            sort.setTableCode(configuredSort.getTableCode());
                            sort.setFieldCode(configuredSort.getFieldCode());
                            sort.setMode(configuredSort.getMode());
                            sorts.add(sort);
                        }
                        request.setSorts(sorts);
                        request.setOrderTableCode("ms_visit_record");
                        request.setOrderFieldCode(sorts.get(0).getFieldCode());
                        request.setOrderMode(sorts.get(0).getMode());
                    }
                    if (config.getColumns() != null && !config.getColumns().isEmpty()) {
                        List<FieldDTO> selected = new ArrayList<>();
                        for (TemplateSearchConfig.Column column : config.getColumns()) {
                            FieldDTO field = available.get(column.getFieldCode());
                            if (field == null) {
                                throw new BizException("检索模板中的展示字段已不可用: " + column.getFieldCode());
                            }
                            selected.add(field);
                        }
                        columns = selected;
                    }
                }
            }
        }

        request.setColumnList(columns);
        request.setHighlight(true);
        SearchVo pageData = searchV2Component.search(request);
        if (saveSearchLog) {
            logSearchService.saveLog(request);
        }
        return pageData;
    }
}
