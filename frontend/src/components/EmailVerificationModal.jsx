import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import './EmailVerificationModal.css';

const EmailVerificationModal = ({ 
  isOpen, 
  email, 
  onClose, 
  onVerify, 
  onResend,
  resendDisabled,
  resendTimer 
}) => {
  const [verificationCode, setVerificationCode] = useState(['', '', '', '', '', '']);
  const navigate = useNavigate();

  // Reset verification code when modal opens
  useEffect(() => {
    if (isOpen) {
      setVerificationCode(['', '', '', '', '', '']);
    }
  }, [isOpen]);

  const handleVerificationInputChange = (index, value) => {
    if (value.length > 1) return; // Only allow single digit
    
    const newCode = [...verificationCode];
    newCode[index] = value;
    setVerificationCode(newCode);
    
    // Auto-focus next input
    if (value && index < 5) {
      const nextInput = document.querySelector(`input[data-index="${index + 1}"]`);
      if (nextInput) nextInput.focus();
    }
  };

  const handleVerificationKeyDown = (index, e) => {
    if (e.key === 'Backspace' && !verificationCode[index] && index > 0) {
      // Move to previous input on backspace if current is empty
      const prevInput = document.querySelector(`input[data-index="${index - 1}"]`);
      if (prevInput) prevInput.focus();
    }
  };

  const handleVerify = () => {
    const codeString = verificationCode.join('');
    if (codeString.length === 6) {
      onVerify(codeString);
    }
  };

  const handleClose = () => {
    setVerificationCode(['', '', '', '', '', '']);
    onClose();
  };

  const handleOtherAccountLogin = () => {
    onClose();
    navigate('/login/email');
  };

  if (!isOpen) return null;

  return (
    <div className="modal-overlay">
      <div className="verification-modal">
        <div className="modal-header">
          <h2 className="modal-title">VIM's</h2>
          <button 
            className="modal-close-btn"
            onClick={handleClose}
          >
            ×
          </button>
        </div>
        
        <div className="modal-content">
          <div className="verification-messages">
            <p>이메일이 전송되었습니다.</p>
            <p>계정을 보호하려면 추가 확인이 필요합니다.</p>
            <p>계속하려면 이메일을 확인하세요</p>
          </div>
          
          <div className="email-display">
            {email}
          </div>
          
          <div className="verification-code-inputs">
            {verificationCode.map((digit, index) => (
              <input
                key={index}
                type="text"
                maxLength="1"
                value={digit}
                onChange={(e) => handleVerificationInputChange(index, e.target.value)}
                onKeyDown={(e) => handleVerificationKeyDown(index, e)}
                className={`verification-input ${digit ? 'filled' : ''}`}
                data-index={index}
                inputMode="numeric"
                pattern="[0-9]*"
              />
            ))}
          </div>
          
          <button 
            type="button" 
            onClick={handleVerify}
            className="modal-confirm-btn"
            disabled={verificationCode.join('').length !== 6}
          >
            확인
          </button>
          
          <button
            type="button"
            onClick={onResend}
            disabled={resendDisabled}
            className="modal-resend-btn"
          >
            {resendDisabled 
              ? `다시 보내기 (${resendTimer}s)` 
              : '다시 보내기'
            }
          </button>
        </div>
        
        <button 
          className="other-account-login"
          onClick={handleOtherAccountLogin}
        >
          다른 계정으로 로그인
        </button>
      </div>
    </div>
  );
};

export default EmailVerificationModal; 