package com.jiayuan.modules.template.service;

import com.jiayuan.common.service.CrudService;
import com.jiayuan.modules.template.dto.FieldDTO;
import com.jiayuan.modules.template.dto.TableFieldCodePair;
import com.jiayuan.modules.template.dto.TableFieldDTO;
import com.jiayuan.modules.template.entity.TableFieldEntity;

import java.util.List;
import java.util.Set;

/**
 * 字段 Service。
 */
public interface TableFieldService extends CrudService<TableFieldEntity, TableFieldDTO> {

    List<TableFieldDTO> getFieldList(Long tableId, String fieldName);

    FieldDTO getField(String fieldName, String tableName);

    List<FieldDTO> getFieldList(List<Long> fieldIds);

    void saveTableField(TableFieldDTO dto);

    void updateTableField(TableFieldDTO dto);

    void deleteAll();

    void deleteByTableCode(long tableId);

    List<TableFieldEntity> findList();

    List<FieldDTO> getPrimaryFieldList(Set<Long> tableIds);

    List<FieldDTO> getFieldListByCodes(List<TableFieldCodePair> codePairs);

    void switchFieldsStatus(TableFieldDTO dto);

    List<FieldDTO> getShowFieldsByTableId(String tableId);

    /**
     * 统计有效、启用展示且未删除的字段数量。
     */
    long countVisibleEffectiveFields();
}
