import React, { useState } from 'react';
import { Button, Form, Input, Typography } from 'antd';
import { LockOutlined } from '@ant-design/icons';

export interface ResetPasswordValues {
  newPassword: string;
  confirmPassword: string;
}

interface ResetPasswordFormProps {
  username: string;
  submitting?: boolean;
  /** 後端回傳的新密碼錯誤（例如與歷史密碼重複） */
  serverError?: string;
  onSubmit: (values: ResetPasswordValues) => void;
  onBack: () => void;
}

const MIN_LENGTH = 8;
const COMPLEXITY = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[!@#$%^&*()_+\-=[\]{};':"\\|,.<>/?]).+$/;

/** 與後端 PasswordRule 相同的規則，先在前端擋下；以後端檢核為準 */
const validatePassword = (username: string, values: ResetPasswordValues) => {
  const errors: Partial<Record<keyof ResetPasswordValues, string>> = {};
  const pwd = values.newPassword || '';
  if (!pwd) errors.newPassword = '請輸入新密碼';
  else if (pwd.length < MIN_LENGTH) errors.newPassword = `新密碼長度至少 ${MIN_LENGTH} 碼`;
  else if (!COMPLEXITY.test(pwd)) errors.newPassword = '新密碼須包含大寫、小寫英文字母、數字及符號';
  else if (pwd.toLowerCase() === username.toLowerCase()) errors.newPassword = '新密碼不可與帳號相同';
  if (!values.confirmPassword) errors.confirmPassword = '請再次輸入新密碼';
  else if (values.confirmPassword !== pwd) errors.confirmPassword = '兩次輸入的新密碼不一致';
  return errors;
};

/** 忘記密碼第三步：設定新密碼 */
const ResetPasswordForm: React.FC<ResetPasswordFormProps> = ({ username, submitting, serverError, onSubmit, onBack }) => {
  const [errors, setErrors] = useState<Partial<Record<keyof ResetPasswordValues, string>>>({});

  const handleFinish = (values: ResetPasswordValues) => {
    const next = validatePassword(username, values);
    setErrors(next);
    if (Object.keys(next).length === 0) {
      onSubmit(values);
    }
  };

  const newPasswordError = errors.newPassword || serverError;

  return (
    <Form<ResetPasswordValues>
      layout="vertical"
      requiredMark={false}
      onFinish={handleFinish}
      onValuesChange={(changed) => {
        const field = Object.keys(changed)[0] as keyof ResetPasswordValues;
        setErrors((prev) => ({ ...prev, [field]: undefined }));
      }}
      initialValues={{ newPassword: '', confirmPassword: '' }}
    >
      <Typography.Paragraph style={{ fontSize: 16 }}>
        請為帳號 <b>{username}</b> 設定新密碼。密碼至少 {MIN_LENGTH} 碼，須包含大寫、小寫英文字母、數字及符號，
        設定完成後帳號會一併解鎖。
      </Typography.Paragraph>

      <Form.Item
        label="新密碼"
        name="newPassword"
        help={newPasswordError}
        validateStatus={newPasswordError ? 'error' : undefined}
      >
        <Input.Password
          placeholder="輸入英文字母須區分大小寫"
          autoComplete="new-password"
          prefix={<LockOutlined style={{ color: '#ccc' }} />}
        />
      </Form.Item>

      <Form.Item
        label="確認新密碼"
        name="confirmPassword"
        help={errors.confirmPassword}
        validateStatus={errors.confirmPassword ? 'error' : undefined}
      >
        <Input.Password
          placeholder="請再次輸入新密碼"
          autoComplete="new-password"
          prefix={<LockOutlined style={{ color: '#ccc' }} />}
        />
      </Form.Item>

      <Button type="primary" block size="large" htmlType="submit" disabled={submitting} style={{ marginTop: 12 }}>
        重設密碼並解鎖
      </Button>
      <Button block size="large" onClick={onBack} disabled={submitting} style={{ marginTop: 12 }}>
        返回登入
      </Button>
    </Form>
  );
};

export default ResetPasswordForm;
