/**
 * 登入錯誤代碼 → 前端處理方式的對照表。
 * 後端（AuthExceptionHandler）回傳 { code, message }，新增代碼只要在這裡加一列，不需要改頁面。
 */

/**
 * - captcha：圖形驗證碼錯誤，標在驗證碼欄位
 * - otp：OTP 錯誤，標在 OTP 欄位，可繼續輸入
 * - restart：MFA 流程失效，需回到帳密步驟重新登入
 * - notice：提示後停在目前步驟（例如重新發送太頻繁）
 * - fatal：其他登入失敗（帳密錯誤、鎖定、停用等），跳出錯誤訊息
 */
export type LoginErrorKind = 'captcha' | 'otp' | 'restart' | 'notice' | 'fatal';

export interface LoginError {
  code: string;
  kind: LoginErrorKind;
  message: string;
}

interface ErrorRule {
  kind: LoginErrorKind;
  /** 後端沒有給 message 時使用 */
  fallback: string;
}

const ERROR_RULES: Record<string, ErrorRule> = {
  CAPTCHA_INVALID: { kind: 'captcha', fallback: '驗證碼錯誤' },
  LOGIN_ACCOUNT_NOT_FOUND: { kind: 'fatal', fallback: '帳號或密碼錯誤' },
  LOGIN_BAD_CREDENTIALS: { kind: 'fatal', fallback: '帳號或密碼錯誤' },
  LOGIN_ACCOUNT_LOCKED: { kind: 'fatal', fallback: '帳號已鎖定' },
  LOGIN_ACCOUNT_DISABLED: { kind: 'fatal', fallback: '帳號已停用' },
  LOGIN_ACCOUNT_EXPIRED: { kind: 'fatal', fallback: '此帳號已失效' },
  LOGIN_EXPIRE_DAY: { kind: 'fatal', fallback: '帳號久未登入已失效' },
  LOGIN_PASSWORD_EXPIRED: { kind: 'fatal', fallback: '密碼已逾期，請變更密碼' },
  LOGIN_FAIL_COUNT_EXCEEDED: { kind: 'fatal', fallback: '登錄失敗次數過多，請重設密碼！' },
  MFA_CHANNEL_UNAVAILABLE: { kind: 'fatal', fallback: '帳號未設定可接收驗證碼的手機或 Email' },
  MFA_SEND_FAILED: { kind: 'notice', fallback: '驗證碼發送失敗，請稍後再試' },
  MFA_OTP_INVALID: { kind: 'otp', fallback: '驗證碼錯誤' },
  MFA_RESEND_TOO_FREQUENT: { kind: 'notice', fallback: '請稍後再重新發送' },
  MFA_RESEND_EXCEEDED: { kind: 'restart', fallback: '重新發送次數已達上限，請重新登入' },
  MFA_ATTEMPTS_EXCEEDED: { kind: 'restart', fallback: '驗證碼錯誤次數過多，請重新登入' },
  MFA_EXPIRED: { kind: 'restart', fallback: '驗證碼已失效，請重新登入' }
};

const DEFAULT_MESSAGE = '登入失敗，請稍後再試';

/** 把 axios 錯誤轉成 LoginError。 */
export const toLoginError = (error: any): LoginError => {
  const data = error?.response?.data;
  const code: string = data?.code || 'UNKNOWN';
  const rule = ERROR_RULES[code];
  const message: string = data?.message || rule?.fallback || DEFAULT_MESSAGE;
  return { code, kind: rule?.kind ?? 'fatal', message };
};
