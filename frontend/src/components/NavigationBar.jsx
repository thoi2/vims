// src/components/NavigationBar.jsx

import { useState } from 'react';
import { useNavigate } from 'react-router-dom';

export default function NavigationBar() {
  const [isLoggedIn, setIsLoggedIn] = useState(true); // 실제로는 context나 localStorage에서 확인
  const navigate = useNavigate();

  const handleLogout = () => {
    // TODO: 실제 로그아웃 처리
    setIsLoggedIn(false);
    alert('로그아웃되었습니다.');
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
        {isLoggedIn ? (
          <>
            <button
              onClick={() => navigate('/profile')}
              style={{
                backgroundColor: 'transparent',
                border: 'none',
                color: 'white',
                cursor: 'pointer',
                fontSize: '1rem'
              }}
            >
              프로필
            </button>
            <button
              onClick={handleLogout}
              style={{
                backgroundColor: '#ef4444',
                color: 'white',
                border: 'none',
                borderRadius: '5px',
                padding: '0.5rem 1rem',
                cursor: 'pointer'
              }}
            >
              로그아웃
            </button>
          </>
        ) : (
          <button
            onClick={() => navigate('/login')}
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
