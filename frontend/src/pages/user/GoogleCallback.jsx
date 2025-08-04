import { useEffect, useRef } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';

const GoogleCallback = () => {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const isProcessingRef = useRef(false);

  useEffect(() => {
    const handleGoogleCallback = async () => {
      const code = searchParams.get('code');
      const error = searchParams.get('error');

      if (error) {
        console.error('Google OAuth error:', error);
        navigate('/?error=oauth_failed');
        return;
      }

      if (!code) {
        console.error('인증 코드가 없습니다.');
        navigate('/?error=no_code');
        return;
      }

      // 이미 처리된 코드인지 확인 (중복 실행 방지)
      const processedCode = sessionStorage.getItem('processedOAuthCode');
      if (processedCode === code) {
        console.log('이미 처리된 OAuth 코드입니다. 중복 실행을 방지합니다.');
        // 이미 처리되었다면 메인 페이지로 이동
        setTimeout(() => {
          navigate('/main');
        }, 100);
        return;
      }

      if (isProcessingRef.current) {
        console.log('이미 처리 중입니다. 중복 실행을 방지합니다.');
        return;
      }
      
      isProcessingRef.current = true;
      
      // 현재 처리 중인 코드 기록
      sessionStorage.setItem('processedOAuthCode', code);

      try {
        console.log('구글 로그인 콜백 처리 시작, 코드:', code);
        
        // 백엔드 구글 로그인 API 호출 (GET 메서드, URL 파라미터 사용)
        const response = await fetch(`/api/oauth/google/login?code=${encodeURIComponent(code)}`, {
          method: 'GET',
          credentials: 'include',
        });

        if (!response.ok) {
          throw new Error(`HTTP error! status: ${response.status}`);
        }

        const data = await response.json();
        console.log('구글 로그인 성공:', data);

        // 응답 헤더에서 토큰 확인
        const authHeader = response.headers.get('Authorization');
        const refreshHeader = response.headers.get('X-Refresh-Token');
        console.log('Authorization 헤더:', authHeader);
        console.log('X-Refresh-Token 헤더:', refreshHeader);

        // 토큰 저장 (쿠키 시도 후 sessionStorage fallback)
        if (authHeader && authHeader.startsWith('Bearer ')) {
          const accessToken = authHeader.substring(7);
          
          try {
            // 쿠키 설정 시도
            document.cookie = `accessToken=${accessToken}; path=/`;
            console.log('accessToken을 쿠키에 설정했습니다.');
          } catch (error) {
            console.error('쿠키 설정 오류:', error);
          }
          
          // 쿠키 설정 여부와 관계없이 sessionStorage에도 저장 (보험용)
          sessionStorage.setItem('accessToken', accessToken);
          console.log('accessToken을 sessionStorage에 저장했습니다.');
          
          // 즉시 확인
          const savedToken = sessionStorage.getItem('accessToken');
          console.log('sessionStorage에서 즉시 확인:', savedToken ? '저장됨' : '실패');
        }

        if (refreshHeader) {
          try {
            document.cookie = `refreshToken=${refreshHeader}; path=/`;
            console.log('refreshToken을 쿠키에 설정했습니다.');
          } catch (error) {
            console.error('refreshToken 쿠키 설정 오류:', error);
          }
          
          // sessionStorage에도 저장
          sessionStorage.setItem('refreshToken', refreshHeader);
          console.log('refreshToken을 sessionStorage에 저장했습니다.');
        }

        // 사용자 정보 저장
        if (data.user) {
          localStorage.setItem('user', JSON.stringify(data.user));
          console.log('사용자 정보를 localStorage에 저장했습니다.');
          console.log('저장된 사용자 정보:', data.user);
        }

        console.log('구글 로그인 완료, 메인 페이지로 이동');
        
        // 저장된 데이터 최종 확인
        console.log('최종 확인 - sessionStorage accessToken:', sessionStorage.getItem('accessToken'));
        console.log('최종 확인 - localStorage user:', localStorage.getItem('user'));
        
        // 잠시 기다린 후 페이지 이동 (저장 완료 보장)
        setTimeout(() => {
          navigate('/main');
        }, 500);

      } catch (error) {
        console.error('구글 로그인 실패:', error);
        navigate('/?error=login_failed');
      }
    };

    handleGoogleCallback();
    
    // cleanup function
    return () => {
      isProcessingRef.current = false;
    };
  }, [navigate, searchParams]);

  return (
    <div style={{
      display: 'flex',
      justifyContent: 'center',
      alignItems: 'center',
      height: '100vh',
      fontSize: '18px',
      backgroundColor: '#808080',
      color: 'white'
    }}>
      <div style={{
        backgroundColor: '#000000',
        padding: '40px',
        borderRadius: '25px',
        border: '2px solid white',
        textAlign: 'center'
      }}>
        <div style={{ marginBottom: '20px', fontSize: '24px' }}>Google 로그인 처리 중...</div>
        <div style={{ fontSize: '16px', opacity: 0.8 }}>잠시만 기다려주세요</div>
      </div>
    </div>
  );
};

export default GoogleCallback;