import React, { useEffect } from 'react';
import { LoadingSpinnerProps } from './types';

const LoadingSpinner: React.FC<LoadingSpinnerProps> = ({ visible }) => {
  useEffect(() => {
    document.body.style.overflow = visible ? 'hidden' : '';
    return () => {
      document.body.style.overflow = '';
    };
  }, [visible]);

  return visible ? (
    <div className="loader-backdrop">
      <div className="loader d-flex justify-content-center">
        <div className="lds-ring">
          <div />
          <div />
          <div />
          <div />
        </div>
      </div>
    </div>
  ) : null;
};

export default LoadingSpinner;
