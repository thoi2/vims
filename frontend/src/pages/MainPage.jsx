import MenuButton from "../components/MenuButton";
import MeetingCard from "../components/MeetingCard";
import NavigationBar from "../components/NavigationBar";
import { useRef, useLayoutEffect, useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import './MainPage.css';

// 쿠키에서 값을 읽는 헬퍼 함수
const getCookie = (name) => {
  const value = `; ${document.cookie}`;
  const parts = value.split(`; ${name}=`);
  if (parts.length === 2) return parts.pop().split(';').shift();
  return null;
};

export default function MainPage() {
  const navRef = useRef(null);
  const [navHeight, setNavHeight] = useState(0);
  const [isAuthenticated, setIsAuthenticated] = useState(false);
  const [loading, setLoading] = useState(true);
  const navigate = useNavigate();

  // 토큰 검증 로직
  useEffect(() => {
    const checkAuth = async () => {
      // 디버깅: 모든 쿠키 확인
      console.log('현재 쿠키:', document.cookie);
      
      // 쿠키와 sessionStorage에서 토큰 확인 (fallback)
      let accessToken = getCookie('accessToken');
      console.log('쿠키에서 읽은 accessToken:', accessToken);
      
      if (!accessToken) {
        // 쿠키에 없으면 sessionStorage에서 확인
        accessToken = sessionStorage.getItem('accessToken');
        console.log('sessionStorage에서 읽은 accessToken:', accessToken);
      }
      
      if (!accessToken) {
        console.log('토큰이 없습니다. 로그인 페이지로 이동합니다.');
        // 사용자 정보도 정리
        localStorage.removeItem('user');
        sessionStorage.removeItem('accessToken');
        sessionStorage.removeItem('refreshToken');
        sessionStorage.removeItem('processedOAuthCode');
        navigate('/');
        return;
      }

      try {
        // 간단한 토큰 형식 검증 (JWT 형식인지 확인)
        if (accessToken && accessToken.split('.').length === 3) {
          console.log('토큰이 유효한 형식입니다. 인증 처리합니다.');
          setIsAuthenticated(true);
        } else {
          console.log('토큰 형식이 올바르지 않습니다. 로그인 페이지로 이동합니다.');
          // 모든 정보 정리
          localStorage.removeItem('user');
          sessionStorage.removeItem('accessToken');
          sessionStorage.removeItem('refreshToken');
          sessionStorage.removeItem('processedOAuthCode');
          navigate('/');
        }
      } catch (error) {
        console.error('토큰 검증 오류:', error);
        // 모든 정보 정리
        localStorage.removeItem('user');
        sessionStorage.removeItem('accessToken');
        sessionStorage.removeItem('refreshToken');
        sessionStorage.removeItem('processedOAuthCode');
        navigate('/');
      } finally {
        setLoading(false);
      }
    };

    checkAuth();
  }, [navigate]);

  useLayoutEffect(() => {
    if (navRef.current) {
      const height = navRef.current.getBoundingClientRect().height;
      setNavHeight(height);
    }
  }, []);

  // 로딩 중이거나 인증되지 않은 경우
  if (loading) {
    return (
      <div style={{ 
        display: 'flex', 
        justifyContent: 'center', 
        alignItems: 'center', 
        height: '100vh',
        backgroundColor: '#f5f5f5'
      }}>
        <div>로딩 중...</div>
      </div>
    );
  }

  if (!isAuthenticated) {
    return null; // 리다이렉트 중
  }

  return (
    <div className="main-page">
      <div ref={navRef}>
        <NavigationBar />
      </div>

      {/* 흰 세로선 */}
      <div
        className="vertical-divider"
        style={{ top: `${navHeight}px` }}
      />

      <div className="main-content">
        {/* 왼쪽 버튼 영역 */}
        <div className="menu-grid">
          <MenuButton title="New Meeting" subtitle="Set up new meeting" bgColor="#FF8C12" />
          <MenuButton title="Join Meeting" subtitle="via invitation link" bgColor="#583ED2" />
          <MenuButton title="Schedule" subtitle="plan your meeting" bgColor="#583ED2" />
          <MenuButton title="Share Screen" subtitle="Show your work" bgColor="#583ED2" />
        </div>

        {/* 오른쪽 일정 영역 */}
        <div className="schedule-section">
          <div className="pmi-box">
            123 456 7890<br />내 개인 미팅 PMI(ID)
          </div>
          <h3>2025.08.01</h3>
          <MeetingCard title="daily scrum" time="09:30 ~ 10:00" onJoin={() => alert('Join!')} />
          <MeetingCard title="daily scrum" time="09:30 ~ 10:00" onJoin={() => alert('Join!')} />
          <MeetingCard title="daily scrum" time="09:30 ~ 10:00" onJoin={() => alert('Join!')} />
        </div>
      </div>
    </div>
  );
}
