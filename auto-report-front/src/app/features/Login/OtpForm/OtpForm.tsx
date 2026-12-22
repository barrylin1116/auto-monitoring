import React, { useEffect, useRef, useState } from 'react';
import { Button, Form, Input, InputRef, Typography } from 'antd';
import { SafetyOutlined } from '@ant-design/icons';
import {
  LoginError,
  MfaChallenge,
  OTP_CHANNEL_LABEL,
  resendOtp,
  verifyOtp
} from 'app/core/services/loginService';
import { notifyError, notifySuccess } from 'app/common/utils/notify';
import { formatSeconds, useCountdown } from '../useCountdown';

interface OtpFormProps {
  /** 第一步取得的挑戰資訊 */
  challenge: MfaChallenge;
  username: string;
  /** 驗證通過 */
  onVerified: (username: string, token: string) => void;
  /** MFA 流程失效（逾時、次數用完），需回到帳密步驟；message 為空代表使用者自己按返回 */
  onRestart: (message?: string) => void;
  onSubmittingChange?: (submitting: boolean) => void;
}

const OTP_PATTERN = /^\d+$/;

/**
 * 第二步：輸入 OTP。驗證／重新發送都在這裡呼叫 service，LoginMain 只需處理結果。
 */
const OtpForm: React.FC<OtpFormProps> = ({
  challenge: initialChallenge,
  username,
  onVerified,
  onRestart,
  onSubmittingChange
}) => {
  const [challenge, setChallenge] = useState(initialChallenge);
  const [otp, setOtp] = useState('');
  const [error, setError] = useState<string>();
  const [submitting, setSubmitting] = useState(false);
  const [resending, setResending] = useState(false);
  const [sentAt, setSentAt] = useState(() => Date.now());
  const inputRef = useRef<InputRef>(null);

  const resendLeft = useCountdown(challenge.resendAfter, sentAt);
  const expiresLeft = useCountdown(challenge.otpExpiresIn, sentAt);

  useEffect(() => {
    inputRef.current?.focus();
  }, [sentAt]);

  useEffect(() => {
    onSubmittingChange?.(submitting || resending);
  }, [submitting, resending, onSubmittingChange]);

  const handleError = (err: LoginError) => {
    switch (err.kind) {
      case 'otp':
        setError(err.message);
        break;
      case 'restart':
      case 'fatal':
        onRestart(err.message);
        break;
      default:
        notifyError(err.message);
    }
  };

  const handleVerify = async () => {
    const code = otp.trim();
    if (!code) {
      setError('請輸入驗證碼');
      return;
    }
    if (!OTP_PATTERN.test(code)) {
      setError('驗證碼只能是數字');
      return;
    }
    setSubmitting(true);
    try {
      const result = await verifyOtp(challenge.mfaToken, code, username);
      if (result.status === 'authenticated') {
        onVerified(username, result.token);
        return;
      }
      if (result.status === 'error') {
        setOtp('');
        handleError(result.error);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleResend = async () => {
    setResending(true);
    try {
      const result = await resendOtp(challenge.mfaToken);
      if (result.status === 'sent') {
        setChallenge(result.challenge);
        setSentAt(Date.now());
        setOtp('');
        setError(undefined);
        notifySuccess('驗證碼已重新發送');
        return;
      }
      handleError(result.error);
    } finally {
      setResending(false);
    }
  };

  const channelLabel = OTP_CHANNEL_LABEL[challenge.channel] ?? challenge.channel;

  return (
    <Form layout="vertical" requiredMark={false} onFinish={handleVerify}>
      <Typography.Paragraph style={{ fontSize: 16 }}>
        驗證碼已透過{channelLabel}發送至 <b>{challenge.maskedTarget}</b>，
        {expiresLeft > 0 ? `${formatSeconds(expiresLeft)} 內有效。` : '驗證碼已過期，請重新發送。'}
      </Typography.Paragraph>

      <Form.Item
        label="簡訊／Email 驗證碼"
        help={error}
        validateStatus={error ? 'error' : undefined}
      >
        <Input
          ref={inputRef}
          value={otp}
          onChange={(e) => {
            setOtp(e.target.value.replace(/\D/g, ''));
            setError(undefined);
          }}
          inputMode="numeric"
          autoComplete="one-time-code"
          maxLength={10}
          placeholder="請輸入驗證碼"
          prefix={<SafetyOutlined style={{ color: '#ccc' }} />}
        />
      </Form.Item>

      <Button type="primary" block size="large" htmlType="submit" disabled={submitting} style={{ marginTop: 12 }}>
        驗證並登入
      </Button>

      <div style={{ display: 'flex', gap: 12, marginTop: 12 }}>
        <Button block onClick={handleResend} disabled={resendLeft > 0 || resending}>
          {resendLeft > 0 ? `重新發送（${resendLeft} 秒）` : '重新發送驗證碼'}
        </Button>
        <Button block onClick={() => onRestart()} disabled={submitting}>
          返回重新登入
        </Button>
      </div>
    </Form>
  );
};

export default OtpForm;
