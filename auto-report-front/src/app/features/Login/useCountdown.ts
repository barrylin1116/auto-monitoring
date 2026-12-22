import { useEffect, useState } from 'react';

/**
 * 倒數計時（秒）。resetKey 改變時重新從 seconds 開始倒數。
 */
export const useCountdown = (seconds: number, resetKey: unknown): number => {
  const [remaining, setRemaining] = useState(seconds);

  useEffect(() => {
    setRemaining(seconds);
    if (seconds <= 0) {
      return undefined;
    }
    const endAt = Date.now() + seconds * 1000;
    const timer = window.setInterval(() => {
      const left = Math.max(0, Math.ceil((endAt - Date.now()) / 1000));
      setRemaining(left);
      if (left === 0) {
        window.clearInterval(timer);
      }
    }, 1000);
    return () => window.clearInterval(timer);
  }, [seconds, resetKey]);

  return remaining;
};

export const formatSeconds = (total: number): string => {
  const m = Math.floor(total / 60);
  const s = total % 60;
  return `${m}:${String(s).padStart(2, '0')}`;
};
