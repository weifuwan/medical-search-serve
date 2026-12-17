import { getRelationalSymbolList } from '@/services/home/api';
import { ArrowDownOutlined, ArrowUpOutlined } from '@ant-design/icons';
import { Button, DatePicker, Input, message, Select, Space, Table, Tooltip } from 'antd';
import moment from 'moment';
import React, { forwardRef, useEffect, useImperativeHandle, useState } from 'react';
import { commonPrefix, groupPath, newRowId, validateRows } from './conditionExpression';

export type DataSourceType = {
  id?: string;
  key?: string;
  rowId: string;
  fieldId: React.Key;
  selectField?: string;
  fieldVal?: string;
  logic?: string | number;
  relation?: string | number;
  dataType?: string;
  tableCode?: string;
  tableName?: string;
  fieldCode?: string;
  fieldName?: string;
  title?: string;
  groupPath?: number[];
};

interface TableProps {
  eTableData: DataSourceType[];
  handleChange: (data: DataSourceType[]) => void;
  scrollY?: number;
}

export interface ConditionTableRef {
  getTableData: () => Promise<DataSourceType[]>;
  clearTableData: () => void;
}

const TemplateETable = forwardRef<ConditionTableRef, TableProps>((props, ref) => {
  const { eTableData: rows, handleChange, scrollY = 420 } = props;
  const [selected, setSelected] = useState<React.Key[]>([]);
  const [relations, setRelations] = useState<{ code: string | number; desc: string }[]>([]);
  useEffect(() => {
    getRelationalSymbolList().then(({ code, data }) => {
      if (!code) setRelations(data || []);
    });
  }, []);

  useImperativeHandle(ref, () => ({
    getTableData: async () => {
      const error = validateRows(rows);
      if (error) {
        message.warning(error);
        throw new Error(error);
      }
      return rows;
    },
    clearTableData: () => setSelected([]),
  }), [rows]);

  const update = (index: number, patch: Partial<DataSourceType>) =>
    handleChange(rows.map((row, i) => i === index ? { ...row, ...patch } : row));

  const remove = (keys: React.Key[]) => {
    handleChange(rows.filter(row => !keys.includes(row.rowId)));
    setSelected([]);
  };

  const selection = rows.map((row, index) => selected.includes(row.rowId) ? index : -1)
    .filter(index => index >= 0);
  const first = selection[0];
  const last = selection[selection.length - 1];
  const sharedDepth = selection.length ? selection.reduce((depth, index) =>
    Math.min(depth, commonPrefix(groupPath(rows[first]), groupPath(rows[index]))),
    groupPath(rows[first]).length) : 0;

  const addGroup = () => {
    if (selection.length < 2 || last - first + 1 !== selection.length) {
      message.warning('请选择两条或以上连续的条件');
      return;
    }
    const prefix = groupPath(rows[first]).slice(0, sharedDepth);
    const splitsExistingGroup = rows.some((row, index) =>
      (index < first || index > last) &&
      selection.some(i => {
        const path = groupPath(rows[i]);
        return path.length > sharedDepth && commonPrefix(path, groupPath(row)) > sharedDepth;
      }));
    if (splitsExistingGroup) {
      message.warning('请完整选择已有的条件组，或在同一组内选择连续条件');
      return;
    }
    if (selection.some(i => groupPath(rows[i]).length >= 32)) {
      message.warning('条件分组最多嵌套 32 层');
      return;
    }
    const id = Math.max(0, ...rows.flatMap(row => groupPath(row))) + 1;
    handleChange(rows.map((row, index) => index >= first && index <= last
      ? { ...row, groupPath: [...prefix, id, ...groupPath(row).slice(sharedDepth)] } : row));
    setSelected([]);
  };

  const removeGroup = () => {
    if (!sharedDepth) return;
    const id = groupPath(rows[first])[sharedDepth - 1];
    handleChange(rows.map(row => ({ ...row, groupPath: groupPath(row).filter(group => group !== id) })));
    setSelected([]);
  };

  const canMove = (index: number, offset: number) => {
    const other = rows[index + offset];
    return !!other && groupPath(rows[index]).join(',') === groupPath(other).join(',');
  };

  const move = (index: number, offset: number) => {
    if (!canMove(index, offset)) return;
    const next = [...rows];
    // Connectors belong to positions; moving a condition should not move the connector.
    const other = index + offset;
    next[index] = { ...rows[other], logic: rows[index].logic };
    next[other] = { ...rows[index], logic: rows[other].logic };
    handleChange(next);
  };

  return (
    <div className="condition-builder">
      <Space wrap style={{ padding: '8px 12px' }}>
        <Button size="small" disabled={selection.length < 2} onClick={addGroup}>创建条件组</Button>
        <Button size="small" disabled={!sharedDepth} onClick={removeGroup}>取消分组</Button>
        <Button size="small" danger disabled={!selection.length} onClick={() => remove(selected)}>批量移除</Button>
        <span style={{ color: '#888', fontSize: 12 }}>选中连续条件创建分组，可嵌套</span>
      </Space>
      <Table<DataSourceType>
        rowKey="rowId"
        size="small"
        pagination={false}
        dataSource={rows}
        scroll={{ y: scrollY, x: 760 }}
        rowSelection={{ selectedRowKeys: selected, onChange: setSelected }}
        columns={[
          {
            title: '已选字段', width: 220,
            render: (_, row, index) => {
              const path = groupPath(row);
              const opens = path.length - commonPrefix(groupPath(rows[index - 1]), path);
              const closes = path.length - commonPrefix(path, groupPath(rows[index + 1]));
              return (
                <div style={{ borderLeft: path.length ? '3px solid #1677ff' : undefined,
                  paddingLeft: Math.min(path.length, 8) * 6 }}>
                  {opens > 0 && <div style={{ color: '#1677ff', fontSize: 12 }}>条件组 {'('.repeat(opens)}</div>}
                  <div style={{ wordBreak: 'break-all' }}>{row.selectField}</div>
                  {closes > 0 && <div style={{ color: '#1677ff', fontSize: 12 }}>{')'.repeat(closes)}</div>}
                </div>
              );
            },
          },
          {
            title: '符号', width: 100,
            render: (_, row, index) => <Select size="small" style={{ width: '100%' }}
              value={row.relation == null ? undefined : Number(row.relation)} placeholder="请选择"
              options={relations.map(item => ({ label: item.desc, value: Number(item.code) }))}
              onChange={relation => update(index, {
                relation, fieldVal: relation === 7 ? '非空' : Number(row.relation) === 7 ? '' : row.fieldVal,
              })} />,
          },
          {
            title: '检索值', width: 190,
            render: (_, row, index) => {
              const dateRange = String(row.dataType).toLowerCase() === 'date' && Number(row.relation) === 11;
              if (dateRange) {
                const dates = (row.fieldVal || '').split(',').map(value => moment(value, 'YYYY-MM-DD', true));
                return <DatePicker.RangePicker size="small"
                  value={dates.length === 2 && dates.every(date => date.isValid()) ? [dates[0], dates[1]] : null}
                  onChange={(_, dateStrings) => update(index, { fieldVal: dateStrings.join(',') })} />;
              }
              return <Input size="small" disabled={Number(row.relation) === 7} value={row.fieldVal}
                placeholder={Number(row.relation) === 11 ? '起始值,结束值' : '请输入'}
                onChange={event => update(index, { fieldVal: event.target.value })} />;
            },
          },
          {
            title: '与下一条关系', width: 112,
            render: (_, row, index) => <Select size="small" style={{ width: '100%' }}
              disabled={index === rows.length - 1} value={Number(row.logic || 0)}
              options={[{ label: '并且 AND', value: 0 }, { label: '或者 OR', value: 1 }]}
              onChange={logic => update(index, { logic })} />,
          },
          {
            title: '操作', width: 130,
            render: (_, row, index) => <Space size={4} wrap>
              <Tooltip title="上移"><Button type="text" size="small" icon={<ArrowUpOutlined />}
                disabled={!canMove(index, -1)} onClick={() => move(index, -1)} /></Tooltip>
              <Tooltip title="下移"><Button type="text" size="small" icon={<ArrowDownOutlined />}
                disabled={!canMove(index, 1)} onClick={() => move(index, 1)} /></Tooltip>
              <a onClick={() => {
                const next = [...rows];
                next.splice(index + 1, 0, { ...row, rowId: newRowId() });
                handleChange(next);
              }}>复制</a>
              <a onClick={() => remove([row.rowId])}>移除</a>
            </Space>,
          },
        ]}
      />
    </div>
  );
});

export default TemplateETable;
