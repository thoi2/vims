import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { authAPI } from '../api/auth';
import './Signup.css';

const Signup = () => {
  const [formData, setFormData] = useState({
    email: '',
    password: '',
    confirmPassword: '',
    username: ''
  });
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({
    email: '',
    username: '',
    password: '',
    confirmPassword: ''
  });
  const [loading, setLoading] = useState(false);
  const [step, setStep] = useState(1); // 1: 이메일 인증, 2: 회원가입 완료
  const [showVerificationModal, setShowVerificationModal] = useState(false);
  const [verificationCode, setVerificationCode] = useState(['', '', '', '', '', '']);
  const [isEmailVerified, setIsEmailVerified] = useState(false);
  const [resendDisabled, setResendDisabled] = useState(false);
  const [resendTimer, setResendTimer] = useState(0);
  const [serverStatus, setServerStatus] = useState('checking'); // 'checking', 'connected', 'disconnected'
  const [retryCount, setRetryCount] = useState(0);
  const [showServerHelp, setShowServerHelp] = useState(false);
  const navigate = useNavigate();

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFormData({
      ...formData,
      [name]: value
    });

    // Clear field-specific error when user starts typing
    if (fieldErrors[name]) {
      setFieldErrors({
        ...fieldErrors,
        [name]: ''
      });
    }

    // Clear general error when user makes changes
    if (error) {
      setError('');
    }
  };

  const sendVerificationCode = async () => {
    if (!formData.email) {
      setError('이메일을 입력해주세요.');
      return;
    }

    if (!authAPI.validateEmail(formData.email)) {
      setError('이메일 형식이 올바르지 않습니다.');
      return;
    }

    try {
      console.log('Sending verification code to:', formData.email);
      const response = await authAPI.sendVerificationCode(formData.email);
      console.log('Verification code response:', response);
      
      setShowVerificationModal(true);
      setError('');
      setResendDisabled(true);
      setResendTimer(60);
      
      // Start countdown timer
      const timer = setInterval(() => {
        setResendTimer((prev) => {
          if (prev <= 1) {
            setResendDisabled(false);
            clearInterval(timer);
            return 0;
          }
          return prev - 1;
        });
      }, 1000);
    } catch (error) {
      console.error('Verification code error:', error);
      
      if (error.response) {
        // Backend error response
        console.error('Error response:', error.response);
        const errorMessage = error.response.data;
        if (typeof errorMessage === 'string') {
          setError(`인증 코드 발송 실패: ${errorMessage}`);
        } else {
          setError(`인증 코드 발송 실패: ${error.response.status} - ${error.response.statusText}`);
        }
      } else if (error.request) {
        // Network error
        console.error('Network error:', error.request);
        setError('서버에 연결할 수 없습니다. 백엔드 서버가 실행 중인지 확인해주세요.');
      } else {
        // Other error
        console.error('Other error:', error.message);
        setError(`인증 코드 발송 실패: ${error.message}`);
      }
    }
  };

  const verifyCode = async () => {
    const codeString = verificationCode.join('');
    if (codeString.length !== 6) {
      setError('6자리 인증 코드를 모두 입력해주세요.');
      return;
    }

    try {
      console.log('Verifying code:', codeString, 'for email:', formData.email);
      const response = await authAPI.verifyCode(formData.email, codeString);
      console.log('Verify code response:', response);
      
      setIsEmailVerified(true);
      setShowVerificationModal(false);
      setError('');
    } catch (error) {
      console.error('Verify code error:', error);
      
      if (error.response) {
        const errorMessage = error.response.data;
        if (typeof errorMessage === 'string') {
          setError(`인증 실패: ${errorMessage}`);
        } else {
          setError(`인증 실패: ${error.response.status} - ${error.response.statusText}`);
        }
      } else if (error.request) {
        setError('서버에 연결할 수 없습니다. 백엔드 서버가 실행 중인지 확인해주세요.');
      } else {
        setError(`인증 실패: ${error.message}`);
      }
    }
  };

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

  const resendVerificationCode = async () => {
    if (resendDisabled) return;
    
    try {
      console.log('Resending verification code to:', formData.email);
      const response = await authAPI.sendVerificationCode(formData.email);
      console.log('Resend verification code response:', response);
      
      setError('');
      setResendDisabled(true);
      setResendTimer(60);
      
      // Start countdown timer
      const timer = setInterval(() => {
        setResendTimer((prev) => {
          if (prev <= 1) {
            setResendDisabled(false);
            clearInterval(timer);
            return 0;
          }
          return prev - 1;
        });
      }, 1000);
    } catch (error) {
      console.error('Resend verification code error:', error);
      
      if (error.response) {
        const errorMessage = error.response.data;
        if (typeof errorMessage === 'string') {
          setError(`인증 코드 재발송 실패: ${errorMessage}`);
        } else {
          setError(`인증 코드 재발송 실패: ${error.response.status} - ${error.response.statusText}`);
        }
      } else if (error.request) {
        setError('서버에 연결할 수 없습니다. 백엔드 서버가 실행 중인지 확인해주세요.');
      } else {
        setError(`인증 코드 재발송 실패: ${error.message}`);
      }
    }
  };

  const closeVerificationModal = () => {
    setShowVerificationModal(false);
    setVerificationCode(['', '', '', '', '', '']);
    setError('');
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    
    // Clear previous errors
    setError('');
    setFieldErrors({
      email: '',
      username: '',
      password: '',
      confirmPassword: ''
    });

    // Validation checks
    let hasErrors = false;
    const newFieldErrors = {
      email: '',
      username: '',
      password: '',
      confirmPassword: ''
    };

    if (!formData.email) {
      newFieldErrors.email = '이메일을 입력해주세요.';
      hasErrors = true;
    } else if (!authAPI.validateEmail(formData.email)) {
      newFieldErrors.email = '이메일 형식이 올바르지 않습니다.';
      hasErrors = true;
    }

    if (!formData.username) {
      newFieldErrors.username = '사용자명을 입력해주세요.';
      hasErrors = true;
    } else if (!authAPI.validateUsername(formData.username)) {
      newFieldErrors.username = '사용자명은 2-20자 사이여야 합니다.';
      hasErrors = true;
    }

    if (!formData.password) {
      newFieldErrors.password = '비밀번호를 입력해주세요.';
      hasErrors = true;
    } else if (!authAPI.validatePassword(formData.password)) {
      newFieldErrors.password = '비밀번호는 최소 8자 이상이어야 합니다.';
      hasErrors = true;
    }

    if (!formData.confirmPassword) {
      newFieldErrors.confirmPassword = '비밀번호 확인을 입력해주세요.';
      hasErrors = true;
    } else if (formData.password !== formData.confirmPassword) {
      newFieldErrors.confirmPassword = '비밀번호가 일치하지 않습니다.';
      hasErrors = true;
    }

    if (hasErrors) {
      setFieldErrors(newFieldErrors);
      return;
    }

    if (!isEmailVerified) {
      setError('이메일 인증을 완료해주세요.');
      return;
    }

    setLoading(true);
    setError('');

    try {
      const response = await authAPI.signup({
        email: formData.email,
        password: formData.password,
        username: formData.username,
        confirmPassword: formData.confirmPassword
      });
      
      alert('회원가입이 완료되었습니다!');
      navigate('/login');
    } catch (error) {
      if (error.response) {
        // Backend error response
        const errorMessage = error.response.data;
        if (typeof errorMessage === 'string') {
          // Check if it's a field-specific error
          if (errorMessage.includes('이메일') || errorMessage.includes('email')) {
            setFieldErrors(prev => ({ ...prev, email: errorMessage }));
          } else if (errorMessage.includes('사용자명') || errorMessage.includes('username')) {
            setFieldErrors(prev => ({ ...prev, username: errorMessage }));
          } else if (errorMessage.includes('비밀번호') || errorMessage.includes('password')) {
            setFieldErrors(prev => ({ ...prev, password: errorMessage }));
          } else {
            setError(errorMessage);
          }
        } else {
          setError('회원가입에 실패했습니다.');
        }
      } else if (error.request) {
        // Network error
        setError('서버에 연결할 수 없습니다.');
      } else {
        // Other error
        setError('회원가입에 실패했습니다.');
      }
    } finally {
      setLoading(false);
    }
  };

  const handleGoogleLogin = () => {
    window.location.href = `https://accounts.google.com/oauth/authorize?client_id=YOUR_GOOGLE_CLIENT_ID&redirect_uri=${encodeURIComponent(window.location.origin + '/oauth/google/callback')}&response_type=code&scope=email profile`;
  };

  // Check backend server status on component mount
  useEffect(() => {
    const checkServerStatus = async () => {
      try {
        // Try health check first
        await authAPI.healthCheck();
        setServerStatus('connected');
        setRetryCount(0);
        console.log('Backend server is connected');
      } catch (error) {
        console.log('Health check failed, trying fallback...');
        // If health check fails, try a simple GET request to the base URL
        try {
          const response = await fetch('http://localhost:8080/api', {
            method: 'GET',
            mode: 'cors',
            headers: {
              'Content-Type': 'application/json',
            }
          });
          
          if (response.ok || response.status === 404) {
            // 404 is expected if no root endpoint, but server is running
            setServerStatus('connected');
            setRetryCount(0);
            console.log('Backend server is connected (fallback check)');
          } else {
            throw new Error(`Server responded with status: ${response.status}`);
          }
        } catch (fallbackError) {
          console.log('Fallback check also failed:', fallbackError);
          setServerStatus('disconnected');
          console.error('Backend server is not connected:', fallbackError);
        }
      }
    };

    // Add a small delay to ensure component is fully mounted
    const timer = setTimeout(() => {
      checkServerStatus();
    }, 100);

    return () => clearTimeout(timer);
  }, [retryCount]);

  // Retry connection function
  const retryConnection = () => {
    setRetryCount(prev => prev + 1);
  };

  return (
    <div className="auth-container">
      {/* Server Status Indicator */}
      {serverStatus === 'checking' && (
        <div className="server-status checking">
          서버 연결 확인 중...
        </div>
      )}
      {serverStatus === 'disconnected' && (
        <div className="server-status disconnected">
          ⚠️ 백엔드 서버에 연결할 수 없습니다.
          <br />
          <small>백엔드 디렉토리에서 <code>./gradlew bootRun</code> 명령어로 서버를 시작해주세요.</small>
          <br />
          <button onClick={retryConnection} className="retry-btn">
            🔄 재연결 시도
          </button>
          <button onClick={() => setShowServerHelp(true)} className="help-btn">
            ❓ 서버 시작 방법
          </button>
        </div>
      )}
      
      <div className="main-content">
        <div className="auth-left">
          <div className="auth-box">
                         {step === 1 && (
               <form onSubmit={handleSubmit}>
                 <div className="form-group">
                   <div className="input-row">
                     <label className="input-label">Email</label>
                     <div className="email-verification-group">
                       <input
                         type="email"
                         name="email"
                         placeholder=""
                         value={formData.email}
                         onChange={handleChange}
                         required
                       />
                                               <button 
                          type="button" 
                          onClick={sendVerificationCode}
                          className="email-verify-btn"
                          disabled={!formData.email || serverStatus === 'disconnected'}
                        >
                          {serverStatus === 'disconnected' ? '서버 오프라인' : '인증'}
                        </button>
                     </div>
                   </div>
                                       {fieldErrors.email && (
                      <div className="field-error">{fieldErrors.email}</div>
                    )}
                 </div>

                 <div className="form-group">
                   <div className="input-row">
                     <label className="input-label">Username</label>
                     <input
                       type="text"
                       name="username"
                       placeholder=""
                       value={formData.username}
                       onChange={handleChange}
                       required
                     />
                   </div>
                                       {fieldErrors.username && (
                      <div className="field-error">{fieldErrors.username}</div>
                    )}
                 </div>

                 <div className="form-group">
                   <div className="input-row">
                     <label className="input-label">Password</label>
                     <input
                       type="password"
                       name="password"
                       placeholder=""
                       value={formData.password}
                       onChange={handleChange}
                       required
                     />
                   </div>
                 </div>

                 <div className="form-group">
                   <div className="input-row">
                     <label className="input-label">Password Check</label>
                     <input
                       type="password"
                       name="confirmPassword"
                       placeholder=""
                       value={formData.confirmPassword}
                       onChange={handleChange}
                       required
                     />
                   </div>
                                       {fieldErrors.confirmPassword && (
                      <div className="field-error">{fieldErrors.confirmPassword}</div>
                    )}
                 </div>
               </form>
             )}

                         {error && <div className="error-message">{error}</div>}

             <p className="auth-link">
               이미 계정이 있으신가요? <a href="/login">로그인</a>
             </p>
           </div>
         </div>
         
         <div className="auth-right">
           <div className="vims-content">
             <h1 className="vims-text">VIM's</h1>
                           <button 
                className="vims-signup-btn"
                onClick={handleSubmit}
                disabled={loading || !isEmailVerified || serverStatus === 'disconnected'}
              >
                {loading ? 'Signing up...' : serverStatus === 'disconnected' ? '서버 오프라인' : 'Sign up'}
              </button>
           </div>
         </div>
       </div>

       {/* Email Verification Modal */}
       {showVerificationModal && (
         <div className="modal-overlay">
           <div className="verification-modal">
             <div className="modal-header">
               <h2 className="modal-title">vim's</h2>
               <button 
                 className="modal-close-btn"
                 onClick={closeVerificationModal}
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
                 {formData.email}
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
                 onClick={verifyCode}
                 className="modal-confirm-btn"
               >
                 확인
               </button>
               
               <button
                 type="button"
                 onClick={resendVerificationCode}
                 disabled={resendDisabled}
                 className="modal-resend-btn"
               >
                 {resendDisabled 
                   ? `다시 보내기 (${resendTimer}s)` 
                   : '다시 보내기'
                 }
               </button>
             </div>
           </div>
         </div>
               )}

        {/* Server Help Modal */}
        {showServerHelp && (
          <div className="modal-overlay">
            <div className="verification-modal">
              <div className="modal-header">
                <h2 className="modal-title">백엔드 서버 시작 방법</h2>
                <button 
                  className="modal-close-btn"
                  onClick={() => setShowServerHelp(false)}
                >
                  ×
                </button>
              </div>
              
              <div className="modal-content">
                <div className="server-help-content">
                  <h3>1. 터미널에서 백엔드 디렉토리로 이동</h3>
                  <code>cd ../backend</code>
                  
                  <h3>2. Gradle을 사용하여 서버 시작</h3>
                  <code>./gradlew bootRun</code>
                  
                  <h3>3. 서버가 정상적으로 시작되면</h3>
                  <p>다음과 같은 메시지가 표시됩니다:</p>
                  <code>Started VimsApplication in X.XXX seconds</code>
                  
                  <h3>4. 프론트엔드에서 재연결 시도</h3>
                  <p>서버가 시작된 후 위의 "재연결 시도" 버튼을 클릭하세요.</p>
                </div>
              </div>
            </div>
          </div>
        )}
      </div>
    );
  };

export default Signup;