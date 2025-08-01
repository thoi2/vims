// components/ProfileCard.jsx
// import './ProfileCard.css';

// onEdit 수정 필요
export default function ProfileCard({ username, email, onEdit }) {
    return(
        <div className="profile-box">
            <img src="" alt="./assets/userIconBasic.jpg" className="profile-avatar"/>
            <div className="profile-info">
                <p className="username">{username}</p>
                <p className="email">{email}</p>
            </div>
            <button className="edit-button" onClick={onEdit}>edit</button>
        </div>
    )
}