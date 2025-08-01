// src/components/MeetingCard.jsx

export default function MeetingCard({ title, time, onJoin }){
    return (
        <div style={{
            backgroundColor: '#2e2e2e',
            borderRadius: '12px',
            padding: '1rem',
            display: 'flex',
            justifyContent: 'space-between',
            alignItems : 'center',
            marginBottom: '10px',
            color: 'white',
        }}>
            <div>
                <div style={{ fontWeight: 'bold' }}>{title}</div>
                <div>{time}</div>
            </div>
            <button style={{ 
                backgroundColor: '#583ED2', 
                borderRadius: '10px',
                padding: '5px 10px',
                color: 'white',
                }}
                onClick={onJoin}
            >
                Join
            </button>

        </div>
    );
}
