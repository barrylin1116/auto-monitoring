import React, { useState } from 'react';
import { Button, Form } from 'antd';
import { UserOutlined } from '@ant-design/icons';
import CaptchaField from '../LoginForm/CaptchaField';
import InputAccount from '../LoginForm/InputAccount';

export interface ForgotAccountValues {
  username: string;
  captchaCode: string;
}

interface ForgotAccountFormProps {
  captchaImg: string;
  captchaLoading?: boolean;
  submitting?: boolean;
  /** 後端回傳的圖形驗證碼錯誤 */
  captchaError?: string;
  onRefreshCaptcha: () => void;
  onSubmit: (values: ForgotAccountValues) => void;
  onBack: () => void;
}

/** 忘記密碼第一步：輸入帳號與圖形驗證碼 */
const ForgotAccountForm: React.FC<ForgotAccountFormProps> = ({
  captchaImg,
  captchaLoading,
  submitting,
  captchaError,
  onRefreshCaptcha,
  onSubmit,
  onBack
}) => {
  const [errors, setErrors] = useState<Partial<Record<keyof ForgotAccountValues, string>>>({});

  const handleFinish = (values: ForgotAccountValues) => {
    const next: Partial<Record<keyof ForgotAccountValues, string>> = {};
    if (!values.username?.trim()) next.username = '請輸入帳號';
    if (!values.captchaCode?.trim()) next.captchaCode = '請輸入驗證碼';
    setErrors(next);
    if (Object.keys(next).length === 0) {
      onSubmit({ username: values.username.trim(), captchaCode: values.captchaCode.trim() });
    }
  };

  const captchaMessage = errors.captchaCode || captchaError;

  return (
    <Form<ForgotAccountValues>
      layout="vertical"
      requiredMark={false}
      onFinish={handleFinish}
      onValuesChange={(changed) => {
        const field = Object.keys(changed)[0] as keyof ForgotAccountValues;
        setErrors((prev) => ({ ...prev, [field]: undefined }));
      }}
      initialValues={{ username: '', captchaCode: '' }}
    >
      <Form.Item
        label="帳號"
        name="username"
        help={errors.username}
        validateStatus={errors.username ? 'error' : undefined}
      >
        <InputAccount name="username" placeholder="請輸入帳號" prefix={<UserOutlined style={{ color: '#ccc' }} />} />
      </Form.Item>

      <Form.Item
        label="圖形驗證碼"
        name="captchaCode"
        help={captchaMessage}
        validateStatus={captchaMessage ? 'error' : undefined}
      >
        <CaptchaField
          name="captchaCode"
          captchaImg={captchaImg}
          loading={captchaLoading}
          onRefresh={onRefreshCaptcha}
        />
      </Form.Item>

      <Button type="primary" block size="large" htmlType="submit" disabled={submitting} style={{ marginTop: 12 }}>
        發送驗證碼
      </Button>
      <Button block size="large" onClick={onBack} disabled={submitting} style={{ marginTop: 12 }}>
        返回登入
      </Button>
    </Form>
  );
};

export default ForgotAccountForm;
