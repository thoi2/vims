// components/VideoItems.jsx
// import './VideoItem.css'

export default function VideoItems({ thumbnail, title, date, description }){
    return (
        <div className="video-item">
            <img src="" alt="./assets/videoIconBasic" className="thumbnail" />
            <div className="video-text">
                <h4>{title}</h4>
                <p className="video-date">{date}</p>
                <p>{description}</p>
            </div>
        </div>
    )
}
