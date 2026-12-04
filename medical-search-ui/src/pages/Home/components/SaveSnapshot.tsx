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

  const getCountLimit = (currentQuota: SAVEDATAAPI.SearchSnapshotQuota) => {
    const isPeopleDimension = Number(searchRequest.dimension) === 1;
    return {
      maxCount: isPeopleDimension ? currentQuota.maxPeople : currentQuota.maxRecords,
      unit: isPeopleDimension ? '人' : '人次',
      limitLabel: isPeopleDimension ? '单次最大允许保存人数' : '单次最大允许保存人次',
    };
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
    const { maxCount, unit, limitLabel } = getCountLimit(currentQuota);
    if (amount > maxCount) {
      message.warning(
        `当前检索结果共 ${amount.toLocaleString()} ${unit}，超过${limitLabel} ${maxCount.toLocaleString()} ${unit}，请调整检索条件后重试`,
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
    message.success('快照保存任务已提交');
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
    const { maxCount, unit, limitLabel } = getCountLimit(quota);
    if (amount > maxCount) {
      return (
        <Alert
          type="warning"
          showIcon
          message={`当前检索结果共 ${amount.toLocaleString()} ${unit}，${limitLabel}为 ${maxCount.toLocaleString()} ${unit}，超出限制，无法保存。`}
        />
      );
    }
    return (
      <Alert
        type="info"
        showIcon
        message={`当前检索结果共 ${amount.toLocaleString()} ${unit}，${limitLabel}为 ${maxCount.toLocaleString()} ${unit}。`}
      />
    );
  };

  return (
    <ModalForm
      title="保存检索结果快照"
      width={480}
      trigger={
        <Button icon={<DatabaseOutlined />} disabled={disabled}>
          保存结果快照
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
