// router/index.js
import { createRouter, createWebHistory } from 'vue-router'
import MainPage from '../pages/MainPage.vue'
import SignInMain from '../pages/user/SignInMain.vue'
import SigninEmail from '../pages/user/SigninEmail.vue'
import GoogleCallback from '../pages/user/GoogleCallback.vue'
import Profile from '../pages/user/Profile.vue'
import Signup from '../pages/user/Signup.vue'
import PasswordFind from '../pages/user/PasswordFind.vue'

import LibraryDetail from "@/pages/library/LibraryDetail.vue"
import RoomEntry from '../pages/webrtc/RoomEntry.vue' // 새로 추가
import LibraryList from "@/pages/library/LibraryList.vue"
import VideoRoom from '../pages/webrtc/VideoRoom.vue'  // 추가
import Courses from '@/pages/courses/Courses.vue'
import Calendar from "@/pages/calendar/Calendar.vue"

const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/main', component: MainPage },
    { path: '/attendance', redirect: '/calendar' },
    { path: '/', component: SignInMain },           //  로그인 메인
    { path: '/login', component: SigninEmail },     //  이메일 로그인
    { path: '/signup', component: Signup },         // 회원가입
    { path: '/password/find', component: PasswordFind }, // 비밀번호 찾기
    { path: '/main', component: MainPage },         // 메인 페이지
    { path: '/profile', component: Profile },       // 프로필
    { path: '/calendar', component: Calendar },  // 캘린더 기능
    { path: '/library', component: LibraryList },  // 라이브러리 리스트
    { path: '/library/detail/:recordingId', component: LibraryDetail },  // 라이브러리 상세
    { path: '/courses', component: Courses }, // 코스
    { path: '/oauth/google/callback', component: GoogleCallback }, // 구글 콜백
    { path: '/room', name: 'VideoRoom', component: VideoRoom }, // 화상회의 (NEW!)

    // ✅ 회의실 관련 라우트 - 기존 구조 유지
    {
      path: '/room',
      name: 'RoomEntry',
      component: RoomEntry,
      // roomCode가 쿼리 파라미터로 전달되지 않으면 메인으로 리다이렉트
      beforeEnter: (to, from, next) => {
        if (!to.query.roomcode) {
          next('/main')
        } else {
          next()
        }
      }
    },
    {
      path: '/room/:roomCode',
      name: 'VideoRoom',
      component: VideoRoom,
      props: route => ({
        roomCode: route.params.roomCode,
        token: route.query.token,
        participantName: route.query.participantName,
        roomName: route.query.roomName,
        isGuest: route.query.isGuest === 'true',
        participantId: route.query.participantId
      })
    },
  ],
})

export default router
