package com.jiayuan.modules.searchv2.component;

import com.jiayuan.common.constant.Symbol;
import com.jiayuan.common.exception.BizException;
import com.jiayuan.modules.searchv2.cache.MysqlMetaCache;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@RunWith(MockitoJUnitRunner.class)
public class GroupedExpressionTest {
    @Mock
    private MysqlMetaCache mysqlMetaCache;
    @InjectMocks
    private ExpressionParser parser;

    private void metadata() {
        when(mysqlMetaCache.findTableAndFieldCode(anyString(), anyString())).thenAnswer(call ->
                TableFieldInfo.builder().tableCode(call.getArgument(0)).fieldCode(call.getArgument(1))
                        .fieldType("keyword").build());
    }

    @Test
    public void groupedSameIndexBuildsNestedBoolWithMandatoryOr() {
        metadata();
        ExpressionNode tree = parser.parse("([ms_visit_record.sex]=男 and [ms_visit_record.age]>10)"
                + " OR ([ms_visit_record.age]<100 AND [ms_visit_record.sex]=女)").plan();
        assertEquals("ms_visit_record", tree.singleIndex());
        BoolQueryBuilder query = (BoolQueryBuilder) new ExpressionParserComponent().buildIndexQuery(tree);
        assertEquals("1", query.minimumShouldMatch());
        assertEquals(2, query.should().size());
        assertEquals(2, ((BoolQueryBuilder) query.should().get(0)).must().size());
        assertTrue(query.toString().contains("age_seconds"));
    }

    @Test
    public void crossIndexEvaluationPreservesAndPrecedenceAndParentheses() {
        metadata();
        ExpressionNode tree = parser.parse("([a.x]=1 OR [b.x]=1) AND [c.x]=1").plan();
        List<ExpressionNode> indexQueries = new ArrayList<>();
        tree.collectIndexQueries(indexQueries);
        Map<ExpressionNode, Set<String>> matches = new IdentityHashMap<>();
        for (ExpressionNode query : indexQueries) {
            switch (query.singleIndex()) {
                case "a": matches.put(query, Set.of("1", "2")); break;
                case "b": matches.put(query, Set.of("3")); break;
                case "c": matches.put(query, Set.of("2", "3")); break;
                default: fail();
            }
        }
        assertEquals(Set.of("2", "3"), ExpressionParserComponent.evaluateExpression(tree, matches));

        ExpressionNode ungrouped = parser.parse("[a.x]=1 OR [b.x]=1 AND [c.x]=1");
        assertEquals(Symbol.LogicEnum.OR, ungrouped.getLogic());
        assertEquals(Symbol.LogicEnum.AND, ungrouped.getChildren().get(1).getLogic());
    }

    @Test
    public void quotedValuesAndLegacyPrefixRemainSupported() {
        metadata();
        ExpressionNode tree = parser.parse("([a.x]=\"A AND B (C)\" OR *肺炎*[b.x])");
        assertEquals("A AND B (C)", tree.getChildren().get(0).getCondition().getValue());
        assertEquals(Symbol.RelationalEnum.LIKE, tree.getChildren().get(1).getCondition().getOperator());
    }

    @Test
    public void malformedExpressionsAreRejected() {
        metadata();
        for (String expression : List.of("([a.x]=1", "[a.x]=1)", "()", "[a.x]=1 AND",
                "[a.x]=1 [b.x]=2", "[a.x]=1 OR OR [b.x]=2")) {
            try {
                parser.parse(expression);
                fail("Expected rejection: " + expression);
            } catch (BizException expected) {
                // Invalid syntax must not execute a partial query.
            }
        }
    }
}
