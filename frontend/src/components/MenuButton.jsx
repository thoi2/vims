// src/components/MenuButton.jsx

export default function MenuButton({ icon, title, subtitle, bgColor, onClick}) {
    return (
        <button 
            onClick={onClick}
            style={{
                backgroundColor: bgColor,
                borderRadius:'20px',
                padding: '1.5rem',
                color: 'white',
                width: '100%',
                height: '100%',
                textAlign: 'left',
                aspectRatio: '1 / 1',
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'center',
                gap: '0.5rem',
            }}
        >
            <div>{icon}</div>
            <h3>{title}</h3>
            <p>{subtitle}</p>
        </button>
    )
}

