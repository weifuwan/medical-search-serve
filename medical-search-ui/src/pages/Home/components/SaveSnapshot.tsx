import React, { useState } from 'react';
import { history } from '@umijs/max';
import { ModalForm, ProFormText } from '@ant-design/pro-components';
import { Alert, Button, message } from 'antd';
import { DatabaseOutlined } from '@ant-design/icons';
import {
  createSearchSnapshot,
  getSearchSnapshotQuota,
} from '@/services/saveData/api';

interface SaveSnapshotProps {
  searchRequest: HOMEAPI.SnapshotSearchRequest;
  amount: number;
  disabled?: boolean;
}

const SaveSnapshot: React.FC<SaveSnapshotProps> = ({ searchRequest, amount, disabled }) => {
  const [quota, setQuota] = useState<SAVEDATAAPI.SearchSnapshotQuota>();
  const [quotaLoading, setQuotaLoading] = useState(false);
  const countUnit = searchRequest.dimension === 1 ? '人' : '人次';
  const limitName = searchRequest.dimension === 1 ? '人数' : '人次';

  const loadQuota = async (): Promise<SAVEDATAAPI.SearchSnapshotQuota | undefined> => {
    setQuotaLoading(true);
    try {
      const { code, data, msg } = await getSearchSnapshotQuota();
      if (code !== 0 || !data) {
        throw new Error(msg || '获取快照保存限制失败');
      }
      setQuota(data);
      return data;
    } catch (error: any) {
      setQuota(undefined);
      message.error(error?.message || '获取快照保存限制失败，请稍后重试');
      return undefined;
    } finally {
      setQuotaLoading(false);
    }
  };

  const handleOpenChange = (open: boolean) => {
    if (open) {
      void loadQuota();
    }
  };

  const handleSubmit = async (values: { name: string; remark?: string }) => {
    // 提交前刷新一次配额，避免管理员调整限制后仍使用旧值。
    const currentQuota = await loadQuota();
    if (!currentQuota) {
      return false;
    }
    if (!currentQuota.enabled) {
      message.warning('管理员已关闭检索结果在线保存');
      return false;
    }
    if (amount > currentQuota.maxRecords) {
      message.warning(
        `当前检索结果共 ${amount.toLocaleString()} ${countUnit}，超过单次最大允许保存${limitName} ${currentQuota.maxRecords.toLocaleString()} ${countUnit}，请调整检索条件后重试`,
      );
      return false;
    }

    const { code, msg } = await createSearchSnapshot({
      name: values.name,
      remark: values.remark,
      searchRequest,
    });
    if (code !== 0) {
      message.error(msg || '提交失败');
      return false;
    }
    message.success('已提交保存任务');
    sessionStorage.setItem('saveDataActiveTab', 'snapshot');
    history.push('/saveData');
    return true;
  };

  const getQuotaAlert = () => {
    if (quotaLoading) {
      return <Alert type="info" showIcon message="正在检查快照保存限制..." />;
    }
    if (!quota) {
      return <Alert type="warning" showIcon message="暂时无法获取保存限制，请稍后重试。" />;
    }
    if (!quota.enabled) {
      return <Alert type="warning" showIcon message="管理员已关闭检索结果在线保存。" />;
    }
    if (amount > quota.maxRecords) {
      return (
        <Alert
          type="warning"
          showIcon
          message={`当前检索结果共 ${amount.toLocaleString()} ${countUnit}，单次最大允许保存${limitName}为 ${quota.maxRecords.toLocaleString()} ${countUnit}，超出限制，无法保存。`}
        />
      );
    }
    return (
      <Alert
        type="info"
        showIcon
        message={`当前检索结果共 ${amount.toLocaleString()} ${countUnit}，单次最大允许保存 ${quota.maxRecords.toLocaleString()} ${countUnit}。`}
      />
    );
  };

  return (
    <ModalForm
      title="保存检索结果"
      width={480}
      trigger={
        <Button icon={<DatabaseOutlined />} disabled={disabled}>
          保存结果
        </Button>
      }
      modalProps={{ destroyOnClose: true }}
      onOpenChange={handleOpenChange}
      onFinish={handleSubmit}
    >
      <div style={{ marginBottom: 20 }}>{getQuotaAlert()}</div>
      <ProFormText
        name="name"
        label="名称"
        placeholder="请输入快照名称"
        rules={[{ required: true, message: '请输入名称' }]}
      />
      <ProFormText name="remark" label="备注" placeholder="选填" />
    </ModalForm>
  );
};

export default SaveSnapshot;
