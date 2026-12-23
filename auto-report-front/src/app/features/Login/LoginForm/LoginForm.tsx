import React from 'react';
import { Form, Input, Button } from 'antd';
import { UserOutlined, LockOutlined } from '@ant-design/icons';
import CaptchaField from './CaptchaField';
import InputAccount from './InputAccount';
import { LoginFormValues } from '../types';

interface LoginFormProps {
  form: any;
  errors: Partial<Record<keyof LoginFormValues, string>>;
  captchaImg: string;
  captchaLoading: boolean | undefined;
  submitting?: boolean;
  onRefreshCaptcha: () => void;
  onFinish?: (values: any) => void;
  onValuesChange?: (changedValues: any, allValues: any) => void;
  /** 進入忘記密碼流程 */
  onForgotPassword?: () => void;
}


const LoginForm: React.FC<LoginFormProps> = ({
  form,
  errors,
  captchaImg,
  captchaLoading,
  submitting,
  onRefreshCaptcha,
  onFinish,
  onValuesChange,
  onForgotPassword
}) => {
  return (
    <Form
      form={form}
      layout="vertical"
      requiredMark={false}
      onFinish={onFinish}
      onValuesChange={onValuesChange}
      initialValues={{
        memberId: '',
        passPhrase: '',
        captchaCode: ''
      }}
    >
      <Form.Item
        label="帳號"
        name="memberId"
        help={errors.memberId}
        validateStatus={errors.memberId ? 'error' : undefined}
      >
        <InputAccount
          name="memberId"
          placeholder="請輸入帳號"
          prefix={<UserOutlined style={{ color: '#ccc' }} />}
        />
      </Form.Item>

      <Form.Item
        label="密碼"
        name="passPhrase"
        help={errors.passPhrase}
        validateStatus={errors.passPhrase ? 'error' : undefined}
      >
        <Input.Password
          name="passPhrase"
          placeholder="輸入英文字母須區分大小寫"
          prefix={<LockOutlined style={{ color: '#ccc' }} />}
        />
      </Form.Item>

      <Form.Item
        label="圖形驗證碼"
        name="captchaCode"
        help={errors.captchaCode}
        validateStatus={errors.captchaCode ? 'error' : undefined}
      >
        <CaptchaField
          name="captchaCode"
          captchaImg={captchaImg}
          loading={captchaLoading}
          onRefresh={onRefreshCaptcha}
          autoFocus
        />
      </Form.Item>

      <Button type="primary" block size="large" htmlType="submit" disabled={submitting} style={{ marginTop: 12 }}>
        登入
      </Button>

      {onForgotPassword && (
        <div style={{ textAlign: 'right', marginTop: 12 }}>
          <Button type="link" onClick={onForgotPassword} disabled={submitting} style={{ padding: 0 }}>
            忘記密碼？
          </Button>
        </div>
      )}
    </Form>
  );
};

export default LoginForm;