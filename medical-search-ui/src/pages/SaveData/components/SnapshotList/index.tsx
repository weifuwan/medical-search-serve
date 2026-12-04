import React, { useEffect, useRef, useState } from 'react';
import type { ActionType, ProColumns } from '@ant-design/pro-components';
import { ProTable } from '@ant-design/pro-components';
import {
  Button,
  Card,
  Drawer,
  message,
  Popconfirm,
  Space,
  Table,
  Tag,
  Typography,
} from 'antd';
import { DownloadOutlined, ReloadOutlined } from '@ant-design/icons';
import {
  deleteSearchSnapshot,
  downloadSearchSnapshot,
  getSearchSnapshotDetail,
  getSearchSnapshotList,
  getSearchSnapshotQuota,
  getSearchSnapshotRecords,
} from '@/services/saveData/api';
import { exportFun } from '@/utils';

const statusMap: Record<string, { text: string; color: string }> = {
  PENDING: { text: '排队中', color: 'default' },
  RUNNING: { text: '保存中', color: 'processing' },
  SUCCESS: { text: '已完成', color: 'success' },
  FAILED: { text: '失败', color: 'error' },
  EXPIRED: { text: '已过期', color: 'warning' },
};

const formatSize = (value?: number) => {
  const bytes = Number(value || 0);
  if (bytes < 1024) return bytes + ' B';
  if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
  if (bytes < 1024 * 1024 * 1024) return (bytes / 1024 / 1024).toFixed(1) + ' MB';
  return (bytes / 1024 / 1024 / 1024).toFixed(2) + ' GB';
};

const renderCell = (value: any) => {
  if (value === null || value === undefined || value === '') return '-';
  return typeof value === 'object' ? JSON.stringify(value) : String(value);
};

const makeColumns = (columns: any[], rows: any[]) => {
  const source = columns?.length
    ? columns
    : Object.keys(rows?.[0] || {})
        .filter((key) => key !== 'jykj_subTables' && key !== 'key')
        .map((key) => ({ title: key, dataIndex: key }));
  return source.map((column: any) => ({
    title: column.title || column.dataIndex,
    dataIndex: column.dataIndex,
    key: column.dataIndex,
    ellipsis: true,
    render: (value: any) => renderCell(value),
  }));
};

const SnapshotList: React.FC = () => {
  const actionRef = useRef<ActionType>();
  const [quota, setQuota] = useState<any>();
  const [visible, setVisible] = useState(false);
  const [snapshot, setSnapshot] = useState<any>();
  const [snapshotColumns, setSnapshotColumns] = useState<any[]>([]);
  const [rows, setRows] = useState<any[]>([]);
  const [total, setTotal] = useState(0);
  const [current, setCurrent] = useState(1);
  const [pageSize, setPageSize] = useState(20);
  const [loading, setLoading] = useState(false);
  const [downloadingId, setDownloadingId] = useState<string | number>();

  const loadQuota = async () => {
    const result = await getSearchSnapshotQuota();
    if (result.code === 0) setQuota(result.data);
  };

  useEffect(() => {
    loadQuota();
  }, []);

  const handleDelete = async (record: SAVEDATAAPI.SearchSnapshot) => {
    const result = await deleteSearchSnapshot(record.id);
    if (result.code === 0) {
      message.success('已删除');
      actionRef.current?.reload();
      loadQuota();
    } else {
      message.error(result.msg || '删除失败');
    }
  };

  const handleDownload = async (record: SAVEDATAAPI.SearchSnapshot) => {
    if (record.status !== 'SUCCESS') return;
    setDownloadingId(record.id);
    try {
      const result = await downloadSearchSnapshot(record.id);
      const contentType = String(result?.headers?.['content-type'] || '').toLowerCase();
      if (contentType.includes('json')) {
        let errorMessage = '下载失败';
        if (result?.data && typeof result.data.text === 'function') {
          try {
            const payload = JSON.parse(await result.data.text());
            errorMessage = payload?.msg || errorMessage;
          } catch {
            // Ignore an unreadable error body and show the fallback message.
          }
        }
        message.error(errorMessage);
        return;
      }
      exportFun(result, () => message.success('下载成功'));
    } catch (error: any) {
      message.error(error?.message || '下载失败');
    } finally {
      setDownloadingId(undefined);
    }
  };

  const loadRecords = async (id: number | string, page = 1, size = 20) => {
    setLoading(true);
    const result = await getSearchSnapshotRecords(id, { current: page, pageSize: size });
    if (result.code === 0) {
      setSnapshotColumns(result.data?.columns || []);
      setRows(result.data?.list || []);
      setTotal(result.data?.total || 0);
      setCurrent(page);
      setPageSize(size);
    } else {
      message.error(result.msg || '读取失败');
    }
    setLoading(false);
  };

  const openPreview = async (record: SAVEDATAAPI.SearchSnapshot) => {
    const result = await getSearchSnapshotDetail(record.id);
    if (result.code !== 0) {
      message.error(result.msg || '读取失败');
      return;
    }
    setSnapshot(result.data);
    setVisible(true);
    await loadRecords(record.id, 1, 20);
  };

  const columns: ProColumns<SAVEDATAAPI.SearchSnapshot>[] = [
    { title: '名称', dataIndex: 'name', ellipsis: true },
    {
      title: '状态',
      dataIndex: 'status',
      width: 100,
      hideInSearch: true,
      render: (_, record) => {
        const status = statusMap[record.status] || { text: record.status, color: 'default' };
        return <Tag color={status.color}>{status.text}</Tag>;
      },
    },
    {
      title: '记录数',
      dataIndex: 'savedCount',
      width: 130,
      hideInSearch: true,
      render: (_, record) =>
        (record.savedCount || 0).toLocaleString() + ' / ' + (record.totalCount || 0).toLocaleString(),
    },
    {
      title: '大小',
      dataIndex: 'fileSize',
      width: 110,
      hideInSearch: true,
      render: (_, record) => formatSize(record.fileSize),
    },
    { title: '保存人', dataIndex: 'createUserName', width: 110, hideInSearch: true },
    { title: '保存时间', dataIndex: 'createDate', width: 170, hideInSearch: true },
    { title: '过期时间', dataIndex: 'expireDate', width: 170, hideInSearch: true },
    {
      title: '操作',
      valueType: 'option',
      width: 160,
      render: (_, record) => (
        <Space split={<span style={{ color: '#d9d9d9' }}>|</span>}>
          {record.status === 'SUCCESS' ? (
            <a onClick={() => openPreview(record)}>查看</a>
          ) : (
            <Typography.Text type="secondary">查看</Typography.Text>
          )}
          {record.status === 'SUCCESS' ? (
            <a onClick={() => handleDownload(record)}>下载</a>
          ) : (
            <Typography.Text type="secondary">下载</Typography.Text>
          )}
          {record.status === 'PENDING' || record.status === 'RUNNING' ? (
            <Typography.Text type="secondary">删除</Typography.Text>
          ) : (
            <Popconfirm title="确认删除该快照？" onConfirm={() => handleDelete(record)}>
              <a>删除</a>
            </Popconfirm>
          )}
        </Space>
      ),
    },
  ];

  const mainColumns = makeColumns(snapshotColumns, rows);
  const expandedRowRender = (record: any) => {
    const subTables = record?.jykj_subTables || [];
    if (!subTables.length) return null;
    return (
      <Space direction="vertical" style={{ width: '100%' }}>
        {subTables.map((subTable: any, index: number) => (
          <Card key={subTable.tableName || index} size="small" title={subTable.tableName}>
            <Table
              size="small"
              bordered
              rowKey={(row: any, rowIndex?: number) => row.id || row.visit_no || rowIndex || 0}
              columns={makeColumns(subTable.columns || [], subTable.data || []) as any}
              dataSource={subTable.data || []}
              pagination={false}
              scroll={{ x: 'max-content' }}
            />
          </Card>
        ))}
      </Space>
    );
  };

  return (
    <>
      <ProTable<SAVEDATAAPI.SearchSnapshot>
        headerTitle="结果快照"
        actionRef={actionRef}
        rowKey="id"
        bordered
        search={{ labelWidth: 'auto' }}
        options={{ fullScreen: true }}
        request={getSearchSnapshotList}
        columns={columns}
        toolBarRender={() => [
          <Typography.Text key="quota" type="secondary">
            存储：{formatSize(quota?.usedSizeBytes)} / {formatSize(quota?.totalSizeBytes)}
          </Typography.Text>,
          <Button key="refresh" icon={<ReloadOutlined />} onClick={() => {
            actionRef.current?.reload();
            loadQuota();
          }}>
            刷新
          </Button>,
        ]}
      />
      <Drawer
        title={snapshot?.name || '快照预览'}
        width="90%"
        visible={visible}
        destroyOnClose
        onClose={() => setVisible(false)}
        extra={
          <Button
            type="primary"
            icon={<DownloadOutlined />}
            loading={downloadingId === snapshot?.id}
            disabled={!snapshot || snapshot.status !== 'SUCCESS'}
            onClick={() => snapshot && handleDownload(snapshot)}
          >
            下载
          </Button>
        }
      >
        <Table
          rowKey={(record: any, index?: number) => record.visit_no || record.key || index || 0}
          columns={mainColumns as any}
          dataSource={rows}
          loading={loading}
          bordered
          size="small"
          scroll={{ x: 'max-content' }}
          expandable={{ expandedRowRender }}
          pagination={{
            current,
            pageSize,
            total,
            showSizeChanger: true,
            pageSizeOptions: ['10', '20', '50', '100'],
            onChange: (page, size) => {
              if (snapshot?.id) loadRecords(snapshot.id, page, size);
            },
          }}
        />
      </Drawer>
    </>
  );
};

export default SnapshotList;
