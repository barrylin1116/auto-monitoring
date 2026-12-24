import React, { useEffect, useRef, useState } from 'react';
import { Button, Form, Input, InputRef, Typography } from 'antd';
import { SafetyOutlined } from '@ant-design/icons';
import { LoginError, MfaChallenge, OTP_CHANNEL_LABEL, ResendResult } from 'app/core/services/loginService';
import { notifyError, notifySuccess } from 'app/common/utils/notify';
import { formatSeconds, useCountdown } from '../useCountdown';

interface OtpFormProps {
  /** 第一步取得的挑戰資訊 */
  challenge: MfaChallenge;
  /**
   * 送出驗證碼（登入、忘記密碼各自呼叫自己的 API）。成功時由呼叫端處理下一步並回傳 null；失敗回傳錯誤。
   */
  onVerify: (mfaToken: string, otpCode: string) => Promise<LoginError | null>;
  onResend: (mfaToken: string) => Promise<ResendResult>;
  /** MFA 流程失效（逾時、次數用完），需回到第一步；message 為空代表使用者自己按返回 */
  onRestart: (message?: string) => void;
  onSubmittingChange?: (submitting: boolean) => void;
  /** 送出按鈕文字，預設「驗證並登入」 */
  submitLabel?: string;
  /** 返回按鈕文字，預設「返回重新登入」 */
  restartLabel?: string;
}

const OTP_PATTERN = /^\d+$/;

/**
 * 輸入 OTP。登入與忘記密碼共用：API 由呼叫端傳入，這裡只處理輸入、倒數與錯誤顯示。
 */
const OtpForm: React.FC<OtpFormProps> = ({
  challenge: initialChallenge,
  onVerify,
  onResend,
  onRestart,
  onSubmittingChange,
  submitLabel = '驗證並登入',
  restartLabel = '返回重新登入'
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

  // 驗證失敗回到第一步、或驗證成功進入下一步時，元件會在送出途中被卸載，
  // 卸載時要通知上層結束忙碌狀態，否則上層的 loading 會一直顯示
  const submittingChangeRef = useRef(onSubmittingChange);
  submittingChangeRef.current = onSubmittingChange;
  useEffect(() => () => submittingChangeRef.current?.(false), []);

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
      const err = await onVerify(challenge.mfaToken, code);
      if (err) {
        setOtp('');
        handleError(err);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleResend = async () => {
    setResending(true);
    try {
      const result = await onResend(challenge.mfaToken);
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
        {submitLabel}
      </Button>

      <div style={{ display: 'flex', gap: 12, marginTop: 12 }}>
        <Button block onClick={handleResend} disabled={resendLeft > 0 || resending}>
          {resendLeft > 0 ? `重新發送（${resendLeft} 秒）` : '重新發送驗證碼'}
        </Button>
        <Button block onClick={() => onRestart()} disabled={submitting}>
          {restartLabel}
        </Button>
      </div>
    </Form>
  );
};

export default OtpForm;
