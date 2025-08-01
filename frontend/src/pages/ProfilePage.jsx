// import './ProfilePage.css';
import ProfileCard from "../components/ProfileCard.jsx";
import VideoItems from "../components/VideoItem.jsx";

export default function ProfilePage() {
    return(
        <div className="profile-page">
            <div className="left-section">
                <section className="profile-card">
                    <h2>My Profile</h2>
                    <ProfileCard
                        username="유저명 지정 필요"
                        email="이메일 지정 필요"
                        onEdit={() => alert('Edit clicked')}
                    />
                </section>
                <section className="video-section">6
                    <h2>My Video</h2>
                    <VideoItem
                        thumbnail="/video1.png"
                        title="First Video"
                        date="2025-08-01"
                        description="The explanation of the first video"
                    />

                </section>
            </div>

        </div>
    )
}