package com.jiayuan.modules.searchv2.component;

import cn.hutool.core.util.ReUtil;
import cn.hutool.core.util.StrUtil;
import com.jiayuan.common.constant.Symbol;
import com.jiayuan.common.enums.SearchWay;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.search.component.BuilderQueryUtil;
import com.jiayuan.modules.search.component.matcher.KeywordMatcher;
import com.jiayuan.modules.search.dto.SearchDTO;
import com.jiayuan.modules.search.request.SearchRequest;
import com.jiayuan.modules.searchv2.modal.SearchVo;
import com.jiayuan.modules.template.dto.FieldDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author weifw
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SearchV2Component {

    private final ExpressionParserComponent expressionParserComponent;  // Component for parsing search expressions
    private final KeywordMatcher keywordMatcher;  // Component for matching keywords

    private boolean isKeyword(String expression) {
        return ReUtil.isMatch(Symbol.Type.DATA_SINGLE.getRegex(), expression);
    }

    // 每个导出任务只展开一次关键词，保证分页使用相同的匹配字段。
    public String resolveExportExpression(String expression) {
        if (StrUtil.isBlank(expression)) {
            throw new BizException("检索表达式不能为空");
        }
        if (!isKeyword(expression)) {
            return expression;
        }
        SearchRequest request = new SearchRequest();
        request.setExpression(expression);
        SearchDTO dto = SearchDTO.builder().searchRequest(request).build();
        keywordMatcher.toSetKeywordSearchFields(dto);
        return expressionParserComponent.buildKeywordExpression(dto.getKeywordSearchFields(), expression);
    }

    /**
     * Run the existing keyword/expression detection pipeline using the current
     * Shiro user context. Kept for callers that rely on normal user authentication.
     */
    public List<String> searchVisitNos(String expression) {
        return searchVisitNos(expression, null, false);
    }

    /**
     * Run the patient API search pipeline using an explicitly configured
     * keyword configuration owner. The owner is configuration scope only and
     * is not used to create or impersonate a Shiro principal.
     */
    public List<String> searchVisitNos(String expression, Long keywordConfigUserId) {
        return searchVisitNos(expression, keywordConfigUserId, true);
    }

    private List<String> searchVisitNos(String expression,
                                        Long keywordConfigUserId,
                                        boolean useConfiguredUserId) {
        if (StrUtil.isBlank(expression)) {
            throw new BizException("检索表达式不能为空");
        }
        try {
            boolean keywordMode = isKeyword(expression);
            if (keywordMode) {
                SearchRequest request = new SearchRequest();
                request.setExpression(expression);
                SearchDTO dto = SearchDTO.builder().searchRequest(request).build();

                if (useConfiguredUserId) {
                    if (keywordConfigUserId == null || keywordConfigUserId <= 0) {
                        throw new BizException("患者 API 未配置有效的关键词匹配配置用户 ID，请设置 medical-search.patient-api.keyword-config-user-id");
                    }
                    keywordMatcher.toSetKeywordSearchFields(dto, keywordConfigUserId);
                } else {
                    keywordMatcher.toSetKeywordSearchFields(dto);
                }

                return expressionParserComponent.keywordSearchVisitNos(dto.getKeywordSearchFields(), expression);
            }
            return expressionParserComponent.getMatchedVisitNos(expression);
        } catch (Exception e) {
            String message = StrUtil.isNotBlank(e.getMessage())
                    ? e.getMessage()
                    : "Search expression error, please check and resubmit";
            log.error(message, e);
            throw new BizException(message, e);
        }
    }

    /**
     * Performs search based on the search request
     *
     * @param request The search request containing query parameters
     * @return SearchVo containing search results and metadata
     */
    public SearchVo search(SearchRequest request) {
        request.setExport(false);
        // Build search DTO from request
        SearchDTO dto = SearchDTO.builder().searchRequest(request).build();

        try {
            // Check if the expression matches single data pattern
            final boolean match = isKeyword(request.getExpression());
            // Set search way based on pattern match (KEYWORD or EXPRESSION)
            dto.setSearchWay(match ? SearchWay.KEYWORD : SearchWay.EXPRESSION);

            if (SearchWay.KEYWORD.equals(dto.getSearchWay())) {
                // Save original expression before processing
                String sourceExpression = request.getExpression();
                // Configure keyword search fields in DTO
                keywordMatcher.toSetKeywordSearchFields(dto);
                List<FieldDTO> keywordSearchFields = dto.getKeywordSearchFields();

                // Perform keyword search
                SearchVo searchVo = expressionParserComponent.keywordSearch(keywordSearchFields, request);
                // Restore original expression in request
                request.setExpression(sourceExpression);
                return searchVo;

            } else if (SearchWay.EXPRESSION.equals(dto.getSearchWay())) {
                // Perform expression-based search
                return expressionParserComponent.search(request);
            } else {
                // Invalid search way
                String message = "Search expression error, please check and resubmit";
                throw new BizException(message);
            }

        } catch (Exception e) {
            // Handle exceptions and provide appropriate error message
            String message = StrUtil.isNotBlank(e.getMessage()) ? e.getMessage() : "Search expression error, please check and resubmit";
            log.error(message, e);
            throw new BizException(message, e);
        }
    }
}
