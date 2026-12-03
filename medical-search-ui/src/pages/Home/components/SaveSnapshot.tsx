import React from 'react';
import { history } from '@umijs/max';
import { ModalForm, ProFormText } from '@ant-design/pro-components';
import { Alert, Button, message } from 'antd';
import { DatabaseOutlined } from '@ant-design/icons';
import { createSearchSnapshot } from '@/services/saveData/api';

interface SaveSnapshotProps {
  searchRequest: HOMEAPI.SnapshotSearchRequest;
  amount: number;
  disabled?: boolean;
}

const SaveSnapshot: React.FC<SaveSnapshotProps> = ({ searchRequest, amount, disabled }) => {
  const handleSubmit = async (values: { name: string; remark?: string }) => {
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
      onFinish={handleSubmit}
    >
      <Alert
        type="info"
        showIcon
        message={'将保存全部 ' + (amount || 0).toLocaleString() + ' 条检索结果'}
        style={{ marginBottom: 20 }}
      />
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
