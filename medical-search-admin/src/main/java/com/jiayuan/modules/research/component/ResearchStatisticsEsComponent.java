package com.jiayuan.modules.research.component;

import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.research.dto.ResearchStatisticsRequest;
import com.jiayuan.modules.research.dto.ResearchStatisticsSummaryRequest;
import com.jiayuan.modules.research.dto.EmpiOperationsSummaryDTO;
import com.jiayuan.modules.research.dto.OutpatientSummaryDTO;
import com.jiayuan.modules.research.dto.InpatientSummaryDTO;
import com.jiayuan.modules.research.dto.MedicalTechSummaryDTO;
import lombok.RequiredArgsConstructor;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.QueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.aggregations.Aggregation;
import org.elasticsearch.search.aggregations.AggregationBuilder;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.filter.Filter;
import org.elasticsearch.search.aggregations.bucket.histogram.DateHistogramInterval;
import org.elasticsearch.search.aggregations.bucket.histogram.Histogram;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.metrics.Cardinality;
import org.elasticsearch.search.aggregations.metrics.NumericMetricsAggregation;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * ES 7.x aggregation implementation for the research data center.
 *
 * <p>All queries return aggregation results only (size=0); no patient-level
 * documents or identifiers are returned by these endpoints.</p>
 */
@Component
@RequiredArgsConstructor
public class ResearchStatisticsEsComponent {

    private static final String PATIENT = "patient";
    private static final String VISIT = "ms_visit_record";
    private static final String MZ_REGISTER = "cdr_mz_register_detail";
    private static final String MZ_VISIT = "cdr_mz_visit_detail";
    private static final String MZ_DIAGNOSIS = "cdr_mz_diagnose_detail";
    private static final String MZ_PRESCRIPTION = "cdr_mz_recipel_info";
    private static final String MZ_CHARGE = "cdr_mz_charge_detail";
    private static final String MZ_SETTLEMENT = "cdr_mz_settle_detail";
    private static final String ZY_ADMISSION = "cdr_zy_admission_detail";
    private static final String ZY_DISCHARGE = "cdr_zy_dischargereg";
    private static final String ZY_FIRST_PAGE = "cdr_emr_firstpage_medicalrecord";
    private static final String ZY_DIAGNOSIS = "cdr_zy_diagnose_detail";
    private static final String ZY_CHARGE = "cdr_zy_charge_detail";
    private static final String LAB_REPORT = "cdr_laboratory_report";
    private static final String LAB_DETAIL = "cdr_laboratory_report_detail";
    private static final String CHECK_REPORT = "cdr_check_report";
    private static final String SURGERY = "cdr_surgery_his";
    private static final String TRANSFUSION = "cdr_emr_blood_transrecord";
    private static final String CRITICAL_VALUE = "cdr_criticalvalue_report";
    private static final String ADVERSE_EVENT = "cdr_aers_reportcard";
    private static final String VITAL_SIGNS = "cdr_emr_vitalsigns_measurerecord";

    private static final String OUTPATIENT_MEDICAL_RECORD = "cdr_outpatientmedicalrecord";
    private static final String CHECK_APPLY = "cdr_check_applyinfo";
    private static final String LAB_APPLY = "cdr_laboratory_applyinfo";
    private static final String LAB_REPORT_INFO = "cdr_laboratory_report_info";
    private static final String INPATIENT_ADMISSION_RECORD = "cdr_emr_admissionrecord";
    private static final String DISCHARGE_SUMMARY = "cdr_emr_discharged_briefrecord";
    private static final String FIRST_COURSE_RECORD = "cdr_emr_firstrecord";
    private static final String DAILY_COURSE_RECORD = "cdr_emr_dailyrecord";
    private static final String POST_OPERATION_FIRST_COURSE_RECORD = "cdr_emr_firstrecord_afteropreation";
    private static final String DRUG_ORDER = "cdr_zy_drugorder";
    private static final String OTHER_ORDER = "cdr_zy_otherorder";
    private static final String NURSING_RECORD = "cdr_emr_general_nurserecord";
    private static final String GENERAL_SURGERY_RECORD = "cdr_emr_general_surgeryrecord";
    private static final String ANESTHESIA_SURGERY_RECORD = "cdr_emr_sm_surgeryrecord";
    private static final String ANESTHESIA_RECORD = "cdr_emr_anesthesiarecord";
    private static final String ANESTHESIA_POST_RECORD = "cdr_emr_anesthesia_postrecord";

    private static final String[] UPDATE_TIME_INDICES = {
            PATIENT, MZ_REGISTER, MZ_VISIT, MZ_DIAGNOSIS, MZ_PRESCRIPTION,
            MZ_CHARGE, MZ_SETTLEMENT, ZY_ADMISSION, ZY_DISCHARGE, ZY_DIAGNOSIS,
            "cdr_zy_drugorder", ZY_CHARGE, LAB_REPORT, LAB_DETAIL, CHECK_REPORT,
            SURGERY, CRITICAL_VALUE, ADVERSE_EVENT, VITAL_SIGNS
    };

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter DATE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(BUSINESS_ZONE);
    private static final int CARDINALITY_PRECISION = 40000;

    private final RestHighLevelClient client;

    public Map<String, Object> overview(ResearchStatisticsRequest request, int fieldCount) {
        SearchResponse patientResponse = search(PATIENT, activeQuery(null, request, "delete_flag"),
                cardinality("patient_count", "empi_id.keyword"),
                cardinality("hospital_count", "hospital_id.keyword"));

        SearchResponse visitResponse = search(VISIT, dateQuery("visit_date", request),
                cardinality("visit_count", "visit_no.keyword"),
                AggregationBuilders.min("visit_start").field("visit_date"),
                AggregationBuilders.max("visit_end").field("visit_date"));

        SearchResponse updateResponse = search(UPDATE_TIME_INDICES, QueryBuilders.matchAllQuery(),
                AggregationBuilders.max("last_update").field("last_update_time"));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalPatients", cardinalityValue(patientResponse, "patient_count"));
        result.put("totalVisits", cardinalityValue(visitResponse, "visit_count"));
        result.put("visitStartDate", formatDate(metric(visitResponse.getAggregations(), "visit_start")));
        result.put("visitEndDate", formatDate(metric(visitResponse.getAggregations(), "visit_end")));
        result.put("hospitalCount", cardinalityValue(patientResponse, "hospital_count"));
        result.put("fieldCount", fieldCount);
        result.put("lastDataUpdateTime", formatDate(metric(updateResponse.getAggregations(), "last_update")));
        return result;
    }

    public Map<String, Object> visitTrend(ResearchStatisticsRequest request) {
        SearchResponse response = search(VISIT, dateQuery("visit_date", request),
                cardinality("total_visits", "visit_no.keyword"),
                cardinality("total_patients", "patient_id.keyword"),
                dateHistogram("trend", "visit_date", request.getInterval())
                        .subAggregation(cardinality("visits", "visit_no.keyword"))
                        .subAggregation(cardinality("patients", "patient_id.keyword")),
                terms("visit_types", "visit_type.keyword", request.getTopSize())
                        .subAggregation(cardinality("visits", "visit_no.keyword")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("interval", request.getInterval());
        result.put("trend", readHistogram(response, "trend", "visits", "patients"));
        result.put("visitTypes", readTermsWithDistinct(response, "visit_types", "visits"));
        result.put("totalVisits", cardinalityValue(response, "total_visits"));
        result.put("totalPatients", cardinalityValue(response, "total_patients"));
        result.put("totalRecords", totalHits(response));
        return result;
    }

    public Map<String, Object> patientProfile(ResearchStatisticsRequest request) {
        BoolQueryBuilder query = QueryBuilders.boolQuery()
                .filter(QueryBuilders.existsQuery("empi_id"))
                .mustNot(QueryBuilders.termQuery("delete_flag", 1));
        SearchResponse response = search(PATIENT, query,
                cardinality("total_patients", "empi_id.keyword"),
                terms("gender", "gender", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")),
                terms("province", "province.keyword", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")),
                terms("city", "city.keyword", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")),
                terms("nation", "nation_name.keyword", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")),
                terms("marital_status", "marry_name.keyword", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")),
                terms("occupation", "job_name.keyword", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")),
                terms("insurance", "insurance_name.keyword", request.getTopSize()).subAggregation(cardinality("patients", "empi_id.keyword")));

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalPatients", cardinalityValue(response, "total_patients"));
        result.put("gender", readTermsWithDistinct(response, "gender", "patients"));
        result.put("province", readTermsWithDistinct(response, "province", "patients"));
        result.put("city", readTermsWithDistinct(response, "city", "patients"));
        result.put("nation", readTermsWithDistinct(response, "nation", "patients"));
        result.put("maritalStatus", readTermsWithDistinct(response, "marital_status", "patients"));
        result.put("occupation", readTermsWithDistinct(response, "occupation", "patients"));
        result.put("insurance", readTermsWithDistinct(response, "insurance", "patients"));
        result.put("ageDistribution", Collections.emptyList());
        return result;
    }

    /**
     * EMPI 四项业务增量。operate_type：1/2/3 为新增主索引患者，5 合并，6 拆分，7 疑似确认（去重）。
     */
    public EmpiOperationsSummaryDTO empiOperations(ResearchStatisticsSummaryRequest request) {
        SearchResponse response = search(PATIENT, activeQuery("operate_time", request, "delete_flag"),
                AggregationBuilders.filter("new_master_patients",
                        QueryBuilders.termsQuery("operate_type", 1, 2, 3)),
                AggregationBuilders.filter("merged_patients",
                        QueryBuilders.termQuery("operate_type", 5)),
                AggregationBuilders.filter("split_patients",
                        QueryBuilders.termQuery("operate_type", 6)),
                AggregationBuilders.filter("deduplicated_records",
                        QueryBuilders.termQuery("operate_type", 7)));

        EmpiOperationsSummaryDTO result = new EmpiOperationsSummaryDTO();
        result.setNewMasterPatients(filterCount(response, "new_master_patients"));
        result.setMergedPatients(filterCount(response, "merged_patients"));
        result.setSplitPatients(filterCount(response, "split_patients"));
        result.setDeduplicatedRecords(filterCount(response, "deduplicated_records"));
        return result;
    }



    /**
     * 门诊业务增量，仅返回页面展示的四个数量。
     * 门诊检查申请/报告为检查申请主表与检查报告表中 domain_id=01 的记录数之和。
     */
    public OutpatientSummaryDTO outpatientSummary(ResearchStatisticsSummaryRequest request) {
        long visitRecords = count(MZ_VISIT,
                activeQuery("visit_time", request, "delete_flag"));
        long medicalRecords = count(OUTPATIENT_MEDICAL_RECORD,
                activeQuery("creattime", request, "delete_flag"));

        BoolQueryBuilder prescriptionQuery = QueryBuilders.boolQuery()
                .filter(dateQuery("record_time", request))
                .mustNot(QueryBuilders.termQuery("detail_delete_flag", 1));
        long prescriptions = count(MZ_PRESCRIPTION, prescriptionQuery);

        long outpatientCheckApplications = count(CHECK_APPLY,
                outpatientQuery("apply_time", request, "delete_flag"));
        long outpatientCheckReports = count(CHECK_REPORT,
                outpatientQuery("report_date", request, "delete_flag"));

        OutpatientSummaryDTO result = new OutpatientSummaryDTO();
        result.setOutpatientVisitRecords(visitRecords);
        result.setOutpatientMedicalRecords(medicalRecords);
        result.setOutpatientPrescriptions(prescriptions);
        result.setOutpatientCheckApplicationReports(
                outpatientCheckApplications + outpatientCheckReports);
        return result;
    }



    /**
     * 住院业务增量，仅返回页面展示的八个数量。
     * 病程、医嘱、手术及麻醉指标按对应业务子表汇总，避免返回趋势桶和额外分布。
     */
    public InpatientSummaryDTO inpatientSummary(ResearchStatisticsSummaryRequest request) {
        long caseFiles = count(ZY_FIRST_PAGE,
                activeQuery("out_hospital_date", request, "delete_flag"));
        long admissionRecords = count(INPATIENT_ADMISSION_RECORD,
                dateQuery("in_hospital_date", request));
        long dischargeSummaries = count(DISCHARGE_SUMMARY,
                dateQuery("record_createdate", request));

        long courseRecords = count(FIRST_COURSE_RECORD, dateQuery("record_createdate", request))
                + count(DAILY_COURSE_RECORD, dateQuery("record_createdate", request))
                + count(POST_OPERATION_FIRST_COURSE_RECORD, dateQuery("record_createdate", request));

        long medicalOrders = count(DRUG_ORDER,
                activeQuery("order_issuedate", request, "delete_flag"))
                + count(OTHER_ORDER,
                activeQuery("order_creattime", request, "delete_flag"));

        long nursingRecords = count(NURSING_RECORD,
                dateQuery("record_createdate", request));

        long surgeryRecords = count(GENERAL_SURGERY_RECORD,
                dateQuery("operation_begindate", request))
                + count(ANESTHESIA_SURGERY_RECORD,
                dateQuery("operation_begindate", request));

        long anesthesiaAndPostoperativeFollowUps = count(ANESTHESIA_RECORD,
                dateQuery("record_createdate", request))
                + count(ANESTHESIA_POST_RECORD,
                dateQuery("record_createdate", request));

        InpatientSummaryDTO result = new InpatientSummaryDTO();
        result.setInpatientCaseFiles(caseFiles);
        result.setAdmissionRecords(admissionRecords);
        result.setDischargeSummaries(dischargeSummaries);
        result.setCourseRecords(courseRecords);
        result.setMedicalOrders(medicalOrders);
        result.setNursingRecords(nursingRecords);
        result.setSurgeryRecords(surgeryRecords);
        result.setAnesthesiaAndPostoperativeFollowUpRecords(anesthesiaAndPostoperativeFollowUps);
        return result;
    }



    public Map<String, Object> diseaseDistribution(ResearchStatisticsRequest request) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("outpatient", diseaseBuckets(MZ_DIAGNOSIS, request));
        result.put("inpatient", diseaseBuckets(ZY_DIAGNOSIS, request));
        return result;
    }

    /**
     * 医技业务增量，仅返回检验、检查四项记录数量。
     */
    public MedicalTechSummaryDTO medicalTechSummary(ResearchStatisticsSummaryRequest request) {
        long laboratoryApplications = count(LAB_APPLY,
                activeQuery("author_time", request, "delete_flag"));
        long laboratoryResults = count(LAB_REPORT_INFO,
                activeQuery("report_date", request, "delete_flag"));
        long examinationApplications = count(CHECK_APPLY,
                activeQuery("apply_time", request, "delete_flag"));
        long examinationReports = count(CHECK_REPORT,
                activeQuery("report_date", request, "delete_flag"));

        MedicalTechSummaryDTO result = new MedicalTechSummaryDTO();
        result.setLaboratoryApplications(laboratoryApplications);
        result.setLaboratoryResults(laboratoryResults);
        result.setExaminationApplications(examinationApplications);
        result.setExaminationReports(examinationReports);
        return result;
    }



    private List<Map<String, Object>> diseaseBuckets(String index, ResearchStatisticsRequest request) {
        SearchResponse response = search(index, activeQuery("record_time", request, "delete_flag"),
                terms("diseases", "diagnosis_code.keyword", request.getTopSize())
                        .subAggregation(cardinality("patients", "patient_id.keyword"))
                        .subAggregation(cardinality("visits", "visit_no.keyword"))
                        .subAggregation(terms("names", "diagnosis.keyword", 1)));

        List<Map<String, Object>> result = new ArrayList<>();
        Terms diseases = response.getAggregations().get("diseases");
        if (diseases == null) {
            return result;
        }
        for (Terms.Bucket bucket : diseases.getBuckets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("diagnosisCode", bucket.getKeyAsString());
            row.put("diagnosisName", firstTermKey(bucket.getAggregations(), "names"));
            row.put("patientCount", cardinalityValue(bucket.getAggregations(), "patients"));
            row.put("visitCount", cardinalityValue(bucket.getAggregations(), "visits"));
            row.put("recordCount", bucket.getDocCount());
            result.add(row);
        }
        return result;
    }

    /**
     * 执行仅返回命中总数的查询。search() 已设置 size=0 和 trackTotalHits=true。
     */
    private long count(String index, QueryBuilder query) {
        return totalHits(search(index, query));
    }

    private SearchResponse search(String index, QueryBuilder query, AggregationBuilder... aggregations) {
        return search(new String[]{index}, query, aggregations);
    }

    private SearchResponse search(String[] indices, QueryBuilder query, AggregationBuilder... aggregations) {
        SearchSourceBuilder source = new SearchSourceBuilder()
                .query(query == null ? QueryBuilders.matchAllQuery() : query)
                .size(0)
                .trackTotalHits(true);
        for (AggregationBuilder aggregation : aggregations) {
            source.aggregation(aggregation);
        }
        try {
            return client.search(new SearchRequest(indices).source(source), RequestOptions.DEFAULT);
        } catch (IOException e) {
            throw new BizException("科研统计查询 Elasticsearch 失败: " + e.getMessage(), e);
        }
    }

    private QueryBuilder dateQuery(String dateField, ResearchStatisticsRequest request) {
        BoolQueryBuilder query = QueryBuilders.boolQuery();
        addDateRange(query, dateField, request);
        return query;
    }

    private QueryBuilder dateQuery(String dateField, ResearchStatisticsSummaryRequest request) {
        BoolQueryBuilder query = QueryBuilders.boolQuery();
        addDateRange(query, dateField, request);
        return query;
    }

    private QueryBuilder activeQuery(String dateField,
                                     ResearchStatisticsRequest request,
                                     String deleteField) {
        BoolQueryBuilder query = QueryBuilders.boolQuery()
                .mustNot(QueryBuilders.termQuery(deleteField, 1));
        addDateRange(query, dateField, request);
        return query;
    }

    private QueryBuilder activeQuery(String dateField,
                                     ResearchStatisticsSummaryRequest request,
                                     String deleteField) {
        BoolQueryBuilder query = QueryBuilders.boolQuery()
                .mustNot(QueryBuilders.termQuery(deleteField, 1));
        addDateRange(query, dateField, request);
        return query;
    }

    /**
     * 仅统计门诊域的检查申请或检查报告，避免将住院检查重复计入门诊业务。
     */
    private QueryBuilder outpatientQuery(String dateField,
                                         ResearchStatisticsSummaryRequest request,
                                         String deleteField) {
        BoolQueryBuilder query = QueryBuilders.boolQuery()
                .filter(QueryBuilders.termQuery("domain_id", "01"))
                .filter(QueryBuilders.existsQuery("outpatient_no"))
                .mustNot(QueryBuilders.termQuery(deleteField, 1));
        addDateRange(query, dateField, request);
        return query;
    }

    private void addDateRange(BoolQueryBuilder query, String dateField, ResearchStatisticsRequest request) {
        if (request == null) {
            return;
        }
        addDateRange(query, dateField, request.getStartDate(), request.getEndDate());
    }

    private void addDateRange(BoolQueryBuilder query, String dateField, ResearchStatisticsSummaryRequest request) {
        if (request == null) {
            return;
        }
        addDateRange(query, dateField, request.getStartDate(), request.getEndDate());
    }

    private void addDateRange(BoolQueryBuilder query, String dateField, String startDate, String endDate) {
        if (dateField == null || (startDate == null && endDate == null)) {
            return;
        }
        org.elasticsearch.index.query.RangeQueryBuilder range = QueryBuilders.rangeQuery(dateField);
        if (startDate != null) {
            long startMillis = LocalDate.parse(startDate)
                    .atStartOfDay(BUSINESS_ZONE).toInstant().toEpochMilli();
            range.gte(startMillis);
        }
        if (endDate != null) {
            long endExclusiveMillis = LocalDate.parse(endDate).plusDays(1)
                    .atStartOfDay(BUSINESS_ZONE).toInstant().toEpochMilli();
            range.lt(endExclusiveMillis);
        }
        query.filter(range);
    }

    private org.elasticsearch.search.aggregations.bucket.terms.TermsAggregationBuilder terms(
            String name, String field, int size) {
        return AggregationBuilders.terms(name).field(field).size(size);
    }

    private org.elasticsearch.search.aggregations.metrics.CardinalityAggregationBuilder cardinality(
            String name, String field) {
        return AggregationBuilders.cardinality(name).field(field)
                .precisionThreshold(CARDINALITY_PRECISION);
    }

    private org.elasticsearch.search.aggregations.bucket.histogram.DateHistogramAggregationBuilder dateHistogram(
            String name, String field, String interval) {
        DateHistogramInterval dateInterval;
        if ("day".equals(interval)) {
            dateInterval = DateHistogramInterval.DAY;
        } else if ("week".equals(interval)) {
            dateInterval = DateHistogramInterval.WEEK;
        } else {
            dateInterval = DateHistogramInterval.MONTH;
        }
        return AggregationBuilders.dateHistogram(name)
                .field(field)
                .calendarInterval(dateInterval)
                .timeZone(BUSINESS_ZONE);
    }

    private long totalHits(SearchResponse response) {
        return response.getHits().getTotalHits() == null
                ? 0L
                : response.getHits().getTotalHits().value;
    }

    private long cardinalityValue(SearchResponse response, String name) {
        return cardinalityValue(response.getAggregations(), name);
    }

    private long cardinalityValue(Aggregations aggregations, String name) {
        Cardinality aggregation = aggregations.get(name);
        return aggregation == null ? 0L : aggregation.getValue();
    }

    private Double metric(Aggregations aggregations, String name) {
        Aggregation aggregation = aggregations.get(name);
        if (!(aggregation instanceof NumericMetricsAggregation.SingleValue)) {
            return null;
        }
        double value = ((NumericMetricsAggregation.SingleValue) aggregation).value();
        return Double.isFinite(value) ? value : null;
    }

    private Double filterMetric(SearchResponse response, String filterName, String metricName) {
        Filter filter = response.getAggregations().get(filterName);
        return filter == null ? null : metric(filter.getAggregations(), metricName);
    }

    private long filterCount(SearchResponse response, String filterName) {
        Filter filter = response.getAggregations().get(filterName);
        return filter == null ? 0L : filter.getDocCount();
    }

    private String formatDate(Double epochMillis) {
        if (epochMillis == null) {
            return null;
        }
        return DATE_TIME_FORMAT.format(Instant.ofEpochMilli(epochMillis.longValue()));
    }

    private List<Map<String, Object>> readTerms(SearchResponse response, String name) {
        return readTerms(response.getAggregations(), name);
    }

    private List<Map<String, Object>> readTerms(Aggregations aggregations, String name) {
        List<Map<String, Object>> result = new ArrayList<>();
        Terms terms = aggregations.get(name);
        if (terms == null) {
            return result;
        }
        for (Terms.Bucket bucket : terms.getBuckets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("key", bucket.getKeyAsString());
            row.put("count", bucket.getDocCount());
            result.add(row);
        }
        return result;
    }

    private List<Map<String, Object>> readTermsWithDistinct(
            SearchResponse response, String name, String distinctAggregation) {
        List<Map<String, Object>> result = new ArrayList<>();
        Terms terms = response.getAggregations().get(name);
        if (terms == null) {
            return result;
        }
        for (Terms.Bucket bucket : terms.getBuckets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("key", bucket.getKeyAsString());
            row.put("recordCount", bucket.getDocCount());
            row.put("distinctCount", cardinalityValue(bucket.getAggregations(), distinctAggregation));
            result.add(row);
        }
        return result;
    }

    private List<Map<String, Object>> readHistogram(
            SearchResponse response, String name, String firstMetric, String secondMetric) {
        List<Map<String, Object>> result = new ArrayList<>();
        Histogram histogram = response.getAggregations().get(name);
        if (histogram == null) {
            return result;
        }
        for (Histogram.Bucket bucket : histogram.getBuckets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", bucket.getKeyAsString());
            row.put("recordCount", bucket.getDocCount());
            if (firstMetric != null) {
                row.put("visitCount", cardinalityValue(bucket.getAggregations(), firstMetric));
            }
            if (secondMetric != null) {
                row.put("patientCount", cardinalityValue(bucket.getAggregations(), secondMetric));
            }
            result.add(row);
        }
        return result;
    }

    private List<Map<String, Object>> readHistogramWithTerms(
            SearchResponse response, String histogramName, String termsName, Map<String, String> labels) {
        List<Map<String, Object>> result = new ArrayList<>();
        Histogram histogram = response.getAggregations().get(histogramName);
        if (histogram == null) {
            return result;
        }
        for (Histogram.Bucket bucket : histogram.getBuckets()) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("date", bucket.getKeyAsString());
            row.put("recordCount", bucket.getDocCount());
            row.put("operationTypes", labelTerms(readTerms(bucket.getAggregations(), termsName), labels));
            result.add(row);
        }
        return result;
    }

    private List<Map<String, Object>> labelTerms(
            List<Map<String, Object>> rows, Map<String, String> labels) {
        for (Map<String, Object> row : rows) {
            String key = String.valueOf(row.get("key"));
            row.put("label", labels.getOrDefault(key, "其他"));
        }
        return rows;
    }

    private String firstTermKey(Aggregations aggregations, String name) {
        Terms terms = aggregations.get(name);
        if (terms == null || terms.getBuckets().isEmpty()) {
            return null;
        }
        return terms.getBuckets().get(0).getKeyAsString();
    }
}