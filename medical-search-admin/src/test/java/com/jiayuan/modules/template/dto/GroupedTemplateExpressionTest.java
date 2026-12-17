package com.jiayuan.modules.template.dto;

import org.junit.Test;
import java.util.List;
import static org.junit.Assert.assertEquals;

public class GroupedTemplateExpressionTest {
    @Test
    public void restoresGroupsInSavedConditionOrder() {
        TemplateDTO dto = new TemplateDTO();
        dto.setSearchConfig("{\"conditionGroups\":[[1],[1],[2],[2]]}");
        TemplateFieldDTO sexMale = field(0, "性别", "男", 0, 0);
        TemplateFieldDTO ageGt = field(1, "年龄", "10", 2, 1);
        TemplateFieldDTO ageLt = field(2, "年龄", "100", 4, 0);
        TemplateFieldDTO sexFemale = field(3, "性别", "女", 0, 0);
        dto.setTemplateFieldDTOList(List.of(ageLt, sexMale, sexFemale, ageGt));
        ExpressionParser.parseExpressionOfOptimized(dto);
        assertEquals("([就诊记录.性别]=男 AND [就诊记录.年龄]>10) OR "
                + "([就诊记录.年龄]<100 AND [就诊记录.性别]=女)", dto.getExpression());
    }

    private TemplateFieldDTO field(int sort, String field, String value, int relation, int logic) {
        TemplateFieldDTO dto = new TemplateFieldDTO();
        dto.setSort(sort);
        dto.setTableName("就诊记录");
        dto.setFieldName(field);
        dto.setFieldVal(value);
        dto.setRelation(relation);
        dto.setLogic(logic);
        return dto;
    }
}
