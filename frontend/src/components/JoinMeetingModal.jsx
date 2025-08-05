import React, { useState } from 'react';
import './JoinMeetingModal.css';

const JoinMeetingModal = ({ isOpen, onClose }) => {
  const [username, setUsername] = useState('');

  const handleUsernameChange = (e) => {
    setUsername(e.target.value);
  };

  const handleBack = () => {
    setUsername('');
    onClose();
  };

  const handleJoin = () => {
    console.log('Joining meeting with username:', username);
    // 🧪 MODAL TEST - 기능은 나중에 구현
    alert(`회의 참가: ${username}`);
    setUsername('');
    onClose();
  };

  if (!isOpen) return null;

  return (
    <div className="join-meeting-overlay">
      <div className="join-meeting-modal">
        <div className="join-meeting-header">
          <h2 className="join-meeting-title">vim's</h2>
        </div>
        
        <div className="join-meeting-content">
          <div className="join-meeting-instructions">
            <p className="instruction-text">Enter Your User Name</p>
          </div>
          
          <div className="join-meeting-input-container">
            <input
              type="text"
              className="join-meeting-input"
              placeholder=""
              value={username}
              onChange={handleUsernameChange}
            />
          </div>
          
          <div className="join-meeting-guidance">
            <p className="guidance-text">To join the meeting, please enter your user name.</p>
          </div>
          
          <div className="join-meeting-actions">
            <button
              type="button"
              className="join-meeting-btn back-btn"
              onClick={handleBack}
            >
              Back
            </button>
            <button
              type="button"
              className="join-meeting-btn join-btn"
              onClick={handleJoin}
              disabled={!username.trim()}
            >
              Join
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export default JoinMeetingModal; 