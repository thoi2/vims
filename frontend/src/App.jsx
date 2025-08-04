// App.jsx

import { BrowserRouter as Router, Routes, Route } from 'react-router-dom';
import MainPage from './pages/MainPage';
import SignInMain from './pages/user/SignInMain';
import SinginEmail from './pages/user/SinginEmail';
import GoogleCallback from './pages/user/GoogleCallback';
import SignupPage from './pages/SignupPage';
// import ProfilePage from './pages/ProfilePage'; // 필요시

function App() {
  return (
    <Router>
      <Routes>
        <Route path="/" element={<SignInMain />} />
        <Route path="/main" element={<MainPage />} />
        <Route path="/login/email" element={<SinginEmail />} />
        <Route path="/oauth/google/callback" element={<GoogleCallback />} />
        <Route path="/signup" element={<SignupPage />} />
        {/* <Route path="/profile" element={<ProfilePage />} /> */}
      </Routes>
    </Router>
  );
}

export default App;


