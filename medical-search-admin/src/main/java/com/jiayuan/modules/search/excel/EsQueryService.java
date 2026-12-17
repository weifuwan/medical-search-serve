package com.jiayuan.modules.search.excel;

import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.jiayuan.common.component.DesensitizedComponent;
import com.jiayuan.modules.searchv2.component.ExpressionParserComponent;
import com.jiayuan.modules.searchv2.component.QueryNode;
import com.jiayuan.modules.searchv2.modal.NodeQueryVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.search.SearchHit;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class EsQueryService {

    private final RestHighLevelClient esClient;
    private final ExpressionParserComponent expressionParserComponent;


    /**
     * 查询ES数据并按索引分组
     *
     * @param nodeQueryVo 查询条件
     * @param batch       当前批次的结果ID列表
     * @return 按索引名称分组的查询结果
     * @throws IOException ES查询异常
     */
    public Map<String, List<Map<String, Object>>> queryEsDataGroupByIndex(NodeQueryVo nodeQueryVo, List<String> batch) throws IOException {
        if (CollectionUtils.isEmpty(batch)) {
            return Collections.emptyMap();
        }

        List<org.elasticsearch.action.search.SearchRequest> requests = buildSearchRequests(nodeQueryVo, batch);
        Map<String, List<Map<String, Object>>> indexResultsMap = new HashMap<>();

        for (org.elasticsearch.action.search.SearchRequest request : requests) {

            String indexName = request.indices()[0]; // 获取索引名称
            SearchResponse response = esClient.search(request, RequestOptions.DEFAULT);

            List<Map<String, Object>> indexResults = indexResultsMap.computeIfAbsent(indexName, k -> new ArrayList<>());

            for (SearchHit hit : response.getHits().getHits()) {
                Map<String, Object> sourceMap = hit.getSourceAsMap();
                // 添加索引名称和重新编号的ID
                sourceMap.put("_index", indexName);
                sourceMap.put("_row_id", indexResults.size() + 1); // 从1开始编号
                indexResults.add(sourceMap);
            }

            // 对整个索引的结果列表进行脱敏
            List<Map<String, Object>> desensitizedList = DesensitizedComponent.desensitization(indexResults);
            indexResultsMap.put(indexName, desensitizedList);
        }
        return indexResultsMap;
    }

    /**
     * 构建ES查询请求列表
     */
    private List<org.elasticsearch.action.search.SearchRequest> buildSearchRequests(NodeQueryVo nodeQueryVo, List<String> batch) {
        List<org.elasticsearch.action.search.SearchRequest> requests = new ArrayList<>();

        for (QueryNode queryNode : nodeQueryVo.getQueries()) {
            org.elasticsearch.action.search.SearchRequest request =
                    expressionParserComponent.createDetailSearchRequest(queryNode, batch, 9000);
            requests.add(request);
        }

        return requests;
    }

}
