import React, { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import './SinginEmail.css';

const SinginEmail = () => {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const handleSubmit = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');

    try {
      const response = await fetch('/api/auth/login', {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
        },
        credentials: 'include', // 쿠키 포함
        body: JSON.stringify({
          email: email,
          password: password
        }),
      });

      if (response.ok) {
        const data = await response.json();
        console.log('로그인 성공:', data);
        
        // 로그인 후 쿠키 확인
        console.log('로그인 후 쿠키:', document.cookie);
        
        // 응답 헤더에서 토큰 확인
        const authHeader = response.headers.get('Authorization');
        const refreshHeader = response.headers.get('X-Refresh-Token');
        console.log('Authorization 헤더:', authHeader);
        console.log('X-Refresh-Token 헤더:', refreshHeader);
        
        // 백엔드 쿠키 설정이 안되는 경우 임시로 직접 쿠키 설정
        if (authHeader && authHeader.startsWith('Bearer ')) {
          const accessToken = authHeader.substring(7);
          
          // 여러 방법으로 쿠키 설정 시도
          try {
            // 방법 1: 가장 간단한 쿠키 설정
            document.cookie = `accessToken=${accessToken}; path=/`;
            console.log('accessToken을 간단한 방식으로 쿠키에 설정했습니다.');
            
            // 즉시 확인
            console.log('즉시 쿠키 확인:', document.cookie);
            
            // 방법 2: 더 명시적인 설정
            document.cookie = `accessToken=${accessToken}; path=/; domain=localhost`;
            console.log('accessToken을 domain 포함해서 설정했습니다.');
            
          } catch (error) {
            console.error('쿠키 설정 오류:', error);
          }
        }
        
        if (refreshHeader) {
          try {
            // 간단한 방식으로 refreshToken 설정
            document.cookie = `refreshToken=${refreshHeader}; path=/`;
            console.log('refreshToken을 간단한 방식으로 쿠키에 설정했습니다.');
          } catch (error) {
            console.error('refreshToken 쿠키 설정 오류:', error);
          }
        }
        
        // 사용자 정보만 localStorage에 저장 (토큰은 쿠키 사용)
        if (data.user) {
          localStorage.setItem('user', JSON.stringify(data.user));
          console.log('사용자 정보를 localStorage에 저장했습니다.');
          console.log('저장된 사용자 정보:', data.user);
        }
        
        // 쿠키 설정 후 확인 및 fallback 처리
        setTimeout(() => {
          console.log('쿠키 설정 후:', document.cookie);
          
          // 쿠키 설정이 실패했는지 확인
          const cookieCheck = document.cookie.includes('accessToken=');
          console.log('쿠키에 accessToken 있는지 확인:', cookieCheck);
          
          if (!cookieCheck && authHeader) {
            // 쿠키 설정 실패 시 sessionStorage 사용
            console.log('쿠키 설정 실패. sessionStorage로 fallback 처리합니다.');
            const accessToken = authHeader.substring(7);
            sessionStorage.setItem('accessToken', accessToken);
            if (refreshHeader) {
              sessionStorage.setItem('refreshToken', refreshHeader);
            }
            console.log('토큰을 sessionStorage에 저장했습니다.');
          }
          
          navigate('/main');
        }, 100);
      } else if (response.status === 401) {
        setError('이메일 또는 비밀번호가 올바르지 않습니다.');
      } else {
        setError('로그인 중 오류가 발생했습니다.');
      }
    } catch (error) {
      console.error('로그인 에러:', error);
      setError('네트워크 오류가 발생했습니다.');
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="signin-email-container">
      <div className="signin-email-modal">
        <div className="logo-section">
          <h1 className="logo-text">vim's</h1>
        </div>
        
        <form onSubmit={handleSubmit} className="signin-form">
          <div className="input-group">
            <label htmlFor="email" className="input-label">E-mail</label>
            <input
              type="email"
              id="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="signin-input"
              required
            />
          </div>
          
          <div className="input-group">
            <label htmlFor="password" className="input-label">Password</label>
            <input
              type="password"
              id="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="signin-input"
              required
            />
          </div>
          
          {error && <div className="error-message">{error}</div>}
          
          <button type="submit" className="signin-submit-button" disabled={loading}>
            {loading ? '로그인 중...' : 'Sign in'}
          </button>
        </form>
      </div>
    </div>
  );
};

export default SinginEmail;
