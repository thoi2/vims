import React from 'react';
import './DeleteCommentModal.css';

const DeleteCommentModal = ({ isOpen, onClose, onConfirm }) => {
  const handleCancel = () => {
    onClose();
  };

  const handleDelete = () => {
    console.log('Deleting comment...');
    // 🧪 MODAL TEST - 기능은 나중에 구현
    alert('댓글이 삭제되었습니다.');
    onConfirm();
    onClose();
  };

  if (!isOpen) return null;

  return (
    <div className="delete-comment-overlay">
      <div className="delete-comment-modal">
        <div className="delete-comment-header">
          <p className="delete-comment-message">댓글을 삭제하시겠습니까?</p>
          <button 
            className="delete-comment-close-btn"
            onClick={handleCancel}
          >
            ×
          </button>
        </div>
        
        <div className="delete-comment-actions">
          <button
            type="button"
            className="delete-comment-btn cancel-btn"
            onClick={handleCancel}
          >
            Cancel
          </button>
          <button
            type="button"
            className="delete-comment-btn delete-btn"
            onClick={handleDelete}
          >
            Delete
          </button>
        </div>
      </div>
    </div>
  );
};

export default DeleteCommentModal; 