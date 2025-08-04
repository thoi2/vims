import React from 'react';
import { useNavigate } from 'react-router-dom';
import './SignInMain.css';

const SignInMain = () => {
  const navigate = useNavigate();

  const handleEmailSignIn = () => {
    navigate('/login/email');
  };

  const handleGoogleLogin = () => {
    // 구글 OAuth 로그인 URL로 리다이렉트
    const googleClientId = '45842556858-o14hkpalhlk5jqfljr9724qigdbjo6gf.apps.googleusercontent.com';
    const redirectUri = encodeURIComponent('http://localhost:5173/oauth/google/callback');
    const googleAuthUrl = `https://accounts.google.com/o/oauth2/v2/auth?client_id=${googleClientId}&redirect_uri=${redirectUri}&response_type=code&scope=email profile`;
    
    console.log('구글 로그인 시작, 리다이렉트:', googleAuthUrl);
    window.location.href = googleAuthUrl;
  };

  return (
    <div className="signin-container">
      <div className="signin-modal">
        <div className="logo-section">
          <h1 className="logo-text">vim's</h1>
        </div>
        
        <div className="buttons-section">
          <button className="signin-button email-button" onClick={handleEmailSignIn}>
            Sign in with E-mail
          </button>
          
          <button className="signin-button google-button" onClick={handleGoogleLogin}>
          <img src="https://upload.wikimedia.org/wikipedia/commons/thumb/c/c1/Google_%22G%22_logo.svg/120px-Google_%22G%22_logo.svg.png" alt="Google" className="google-logo" />
            Google로 로그인
          </button>
          
          <button className="signin-button signup-button">
            Sing up
          </button>
        </div>
        
        <div className="footer-text">
          회원가입 후 더 많은 서비스를 이용하세요.
        </div>
      </div>
    </div>
  );
};

export default SignInMain;
