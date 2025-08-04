// src/components/NavigationBar.jsx

import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';

// 쿠키에서 값을 읽는 헬퍼 함수
const getCookie = (name) => {
  const value = `; ${document.cookie}`;
  const parts = value.split(`; ${name}=`);
  if (parts.length === 2) return parts.pop().split(';').shift();
  return null;
};

export default function NavigationBar() {
  const [isLoggedIn, setIsLoggedIn] = useState(false);
  const [user, setUser] = useState(null);
  const navigate = useNavigate();

  // 로그인 상태 및 사용자 정보 확인
  useEffect(() => {
    const checkLoginStatus = () => {
      // 쿠키와 sessionStorage에서 토큰 확인 (fallback)
      let tokenFromCookie = getCookie('accessToken');
      if (!tokenFromCookie) {
        tokenFromCookie = sessionStorage.getItem('accessToken');
      }
      
      const userInfo = localStorage.getItem('user');
      
      const isAuthenticated = !!tokenFromCookie;
      setIsLoggedIn(isAuthenticated);
      
      if (isAuthenticated && userInfo) {
        try {
          const parsedUser = JSON.parse(userInfo);
          setUser(parsedUser);
        } catch (error) {
          console.error('사용자 정보 파싱 오류:', error);
          setUser(null);
        }
      } else {
        setUser(null);
      }
    };

    checkLoginStatus();
    
    // 페이지 변경이나 localStorage 변경 시 상태 업데이트
    window.addEventListener('storage', checkLoginStatus);
    return () => window.removeEventListener('storage', checkLoginStatus);
  }, []);

  const handleLogout = async () => {
    try {
      // 백엔드 로그아웃 API 호출 (선택사항)
      await fetch('/api/auth/logout', {
        method: 'POST',
        credentials: 'include',
      });
    } catch (error) {
      console.error('로그아웃 API 호출 오류:', error);
    }

    // 모든 정보 제거
    localStorage.removeItem('user');
    sessionStorage.removeItem('accessToken');
    sessionStorage.removeItem('refreshToken');
    sessionStorage.removeItem('processedOAuthCode'); // OAuth 코드 기록도 정리
    
    // 쿠키 수동 제거 (백업용)
    document.cookie = 'accessToken=; expires=Thu, 01 Jan 1970 00:00:00 UTC; path=/;';
    document.cookie = 'refreshToken=; expires=Thu, 01 Jan 1970 00:00:00 UTC; path=/;';
    
    setIsLoggedIn(false);
    setUser(null);
    navigate('/');
    console.log('로그아웃되었습니다.');
  };

  return (
    <div style={{
      display: 'flex',
      justifyContent: 'space-between',
      alignItems: 'center',
      padding: '1rem 2rem',
      backgroundColor: '#19181B',
      borderBottom: '1px solid #444'
    }}>
      {/* 좌측 메뉴 */}
      <div style={{ display: 'flex', gap: '2rem', alignItems: 'center' }}>
        <h2 style={{ fontFamily: 'Inria Serif', color: 'white' }}>VIM's</h2>
        <span style={{ color: 'white', cursor: 'pointer' }}>하우스</span>
        <span style={{ color: 'white', cursor: 'pointer' }}>갤러리</span>
        <span style={{ color: 'white', cursor: 'pointer' }}>메시지</span>
        <span style={{ color: 'white', cursor: 'pointer' }}>환경설정</span>
      </div>

      {/* 우측 프로필 / 로그인 */}
      <div style={{ display: 'flex', alignItems: 'center', gap: '1rem' }}>
        {isLoggedIn && user ? (
          <>
            {/* 프로필 아이콘 */}
            <div 
              onClick={() => navigate('/profile')}
              style={{
                width: '40px',
                height: '40px',
                borderRadius: '50%',
                backgroundColor: '#4a5568',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'center',
                cursor: 'pointer',
                border: '2px solid #white',
                transition: 'transform 0.2s'
              }}
              onMouseEnter={(e) => e.target.style.transform = 'scale(1.1)'}
              onMouseLeave={(e) => e.target.style.transform = 'scale(1)'}
            >
              {user.profileImageUrl ? (
                <img 
                  src={user.profileImageUrl} 
                  alt="프로필" 
                  style={{
                    width: '100%',
                    height: '100%',
                    borderRadius: '50%',
                    objectFit: 'cover'
                  }}
                />
              ) : (
                <span style={{ 
                  color: 'white', 
                  fontSize: '18px', 
                  fontWeight: 'bold' 
                }}>
                  {user.username ? user.username.charAt(0).toUpperCase() : 'U'}
                </span>
              )}
            </div>
            
            {/* 환영 메시지 */}
            <span style={{ 
              color: 'white', 
              fontSize: '1rem',
              marginLeft: '0.5rem',
              marginRight: '0.5rem'
            }}>
              {user.username}님 환영합니다
            </span>
            
            {/* 로그아웃 버튼 */}
            <button
              onClick={handleLogout}
              style={{
                backgroundColor: '#ef4444',
                color: 'white',
                border: 'none',
                borderRadius: '5px',
                padding: '0.5rem 1rem',
                cursor: 'pointer',
                fontSize: '0.9rem',
                transition: 'background-color 0.2s'
              }}
              onMouseEnter={(e) => e.target.style.backgroundColor = '#dc2626'}
              onMouseLeave={(e) => e.target.style.backgroundColor = '#ef4444'}
            >
              로그아웃
            </button>
          </>
        ) : (
          <button
            onClick={() => navigate('/')}
            style={{
              backgroundColor: '#3b82f6',
              color: 'white',
              border: 'none',
              borderRadius: '5px',
              padding: '0.5rem 1rem',
              cursor: 'pointer'
            }}
          >
            로그인
          </button>
        )}
      </div>
    </div>
  );
}
