package com.jiayuan.modules.research.component;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.index.query.RangeQueryBuilder;
import org.elasticsearch.search.aggregations.Aggregation;
import org.elasticsearch.search.aggregations.AggregationBuilder;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.bucket.composite.CompositeAggregationBuilder;
import org.elasticsearch.search.aggregations.bucket.composite.ParsedComposite;
import org.elasticsearch.search.aggregations.bucket.composite.TermsValuesSourceBuilder;
import org.elasticsearch.search.aggregations.metrics.NumericMetricsAggregation;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Collections;
import java.util.Map;

/**
 * 科研数据中心统计查询。
 *
 * <p>患者和就诊数据使用 Elasticsearch 中的 patient、ms_visit_record 索引；
 * 只返回统计值，不读取或返回患者明细。</p>
 */
@Component
@RequiredArgsConstructor
public class ResearchStatisticsEsComponent {

    private static final String PATIENT_INDEX = "patient";
    private static final String VISIT_INDEX = "ms_visit_record";
    private static final String PATIENT_ID_FIELD = "empi_id.keyword";
    private static final String VISIT_NO_FIELD = "visit_no.keyword";
    private static final String LAST_UPDATE_TIME_FIELD = "last_update_time";
    private static final String VISIT_DATE_FIELD = "visit_date";
    private static final String DISTINCT_AGGREGATION = "distinct_values";
    private static final int COMPOSITE_PAGE_SIZE = 1000;
    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(BUSINESS_ZONE);

    private final RestHighLevelClient client;

    /**
     * 按患者最后更新时间筛选，并按 empi_id 精确去重。
     */
    public long totalPatients(ResearchStatisticsRequest request) {
        BoolQueryBuilder query = QueryBuilders.boolQuery()
                .filter(QueryBuilders.existsQuery("empi_id"))
                .mustNot(QueryBuilders.termQuery("delete_flag", 1));
        addDateRange(query, LAST_UPDATE_TIME_FIELD, request);
        return countDistinct(PATIENT_INDEX, PATIENT_ID_FIELD, query);
    }

    /**
     * 按就诊日期筛选，并按 visit_no 精确去重。
     */
    public long totalCases(ResearchStatisticsRequest request) {
        BoolQueryBuilder query = QueryBuilders.boolQuery()
                .filter(QueryBuilders.existsQuery("visit_no"));
        addDateRange(query, VISIT_DATE_FIELD, request);
        return countDistinct(VISIT_INDEX, VISIT_NO_FIELD, query);
    }

    /**
     * 获取就诊主索引中的最近就诊日期。
     */
    public String lastUpdateTime() {
        SearchResponse response = search(
                VISIT_INDEX,
                QueryBuilders.matchAllQuery(),
                AggregationBuilders.max("latest_update").field(VISIT_DATE_FIELD)
        );

        Aggregation aggregation = response.getAggregations().get("latest_update");
        if (!(aggregation instanceof NumericMetricsAggregation.SingleValue)) {
            return null;
        }

        double timestamp = ((NumericMetricsAggregation.SingleValue) aggregation).value();
        if (!Double.isFinite(timestamp)) {
            return null;
        }
        return DATE_TIME_FORMAT.format(Instant.ofEpochMilli((long) timestamp));
    }

    /**
     * 使用 Composite Aggregation 分页统计精确去重数量，避免 Cardinality 的近似误差。
     */
    private long countDistinct(String index, String field, QueryBuilder query) {
        long total = 0L;
        Map<String, Object> afterKey = null;

        while (true) {
            CompositeAggregationBuilder aggregation = AggregationBuilders.composite(
                    DISTINCT_AGGREGATION,
                    Collections.singletonList(new TermsValuesSourceBuilder("value").field(field))
            ).size(COMPOSITE_PAGE_SIZE);

            if (afterKey != null) {
                aggregation.aggregateAfter(afterKey);
            }

            SearchResponse response = search(index, query, aggregation);
            ParsedComposite result = response.getAggregations().get(DISTINCT_AGGREGATION);
            if (result == null) {
                throw new BizException("科研统计查询结果缺少去重聚合");
            }

            int bucketCount = result.getBuckets().size();
            if (bucketCount == 0) {
                break;
            }
            total += bucketCount;

            Map<String, Object> nextAfterKey = result.afterKey();
            if (nextAfterKey == null) {
                break;
            }
            if (nextAfterKey.equals(afterKey)) {
                throw new BizException("科研统计去重分页未能继续推进");
            }
            afterKey = nextAfterKey;
        }

        return total;
    }

    private SearchResponse search(String index, QueryBuilder query, AggregationBuilder... aggregations) {
        SearchSourceBuilder source = new SearchSourceBuilder()
                .query(query == null ? QueryBuilders.matchAllQuery() : query)
                .size(0);

        for (AggregationBuilder aggregation : aggregations) {
            source.aggregation(aggregation);
        }

        try {
            return client.search(new SearchRequest(index).source(source), RequestOptions.DEFAULT);
        } catch (IOException e) {
            throw new BizException("科研统计查询 Elasticsearch 失败: " + e.getMessage(), e);
        }
    }

    private void addDateRange(BoolQueryBuilder query,
                              String dateField,
                              ResearchStatisticsRequest request) {
        if (request == null
                || (StringUtils.isBlank(request.getStartDate()) && StringUtils.isBlank(request.getEndDate()))) {
            return;
        }

        RangeQueryBuilder range = QueryBuilders.rangeQuery(dateField);
        if (StringUtils.isNotBlank(request.getStartDate())) {
            long startMillis = LocalDate.parse(request.getStartDate().trim())
                    .atStartOfDay(BUSINESS_ZONE).toInstant().toEpochMilli();
            range.gte(startMillis);
        }
        if (StringUtils.isNotBlank(request.getEndDate())) {
            long endExclusiveMillis = LocalDate.parse(request.getEndDate().trim()).plusDays(1)
                    .atStartOfDay(BUSINESS_ZONE).toInstant().toEpochMilli();
            range.lt(endExclusiveMillis);
        }
        query.filter(range);
    }
}
