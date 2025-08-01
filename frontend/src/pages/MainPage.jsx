import MenuButton from "../components/MenuButton";
import MeetingCard from "../components/MeetingCard";
import NavigationBar from "../components/NavigationBar";
import { useRef, useLayoutEffect, useState } from 'react';
import './MainPage.css';

export default function MainPage() {
  const navRef = useRef(null);
  const [navHeight, setNavHeight] = useState(0);

  useLayoutEffect(() => {
    if (navRef.current) {
      const height = navRef.current.getBoundingClientRect().height;
      setNavHeight(height);
    }
  }, []);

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
